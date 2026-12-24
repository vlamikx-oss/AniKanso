// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.annotations.ApolloExperimental
import com.apollographql.apollo.api.Optional
import com.apollographql.apollo.testing.MapTestNetworkTransport
import com.apollographql.apollo.testing.QueueTestNetworkTransport
import com.apollographql.apollo.testing.enqueueTestNetworkError
import com.apollographql.apollo.testing.enqueueTestResponse
import com.apollographql.apollo.testing.registerTestResponse
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.network.graphql.fragment.CharacterCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StaffCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StudioCardFields
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSeason
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSort
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType
import dev.vlamikx.anikanso.feature.discover.data.graphql.CharacterSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.ChartPageQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.MediaSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.StaffSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.StudioSearchQuery
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import dev.vlamikx.anikanso.core.model.MediaSeason as ModelSeason
import dev.vlamikx.anikanso.core.model.MediaType as ModelType

/** What the Feature makes of AniList's answers, which Apollo's test transport gives (ADR-0078). */
// Apollo's test transport is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ApolloExperimental::class)
class ApolloDiscoverRemoteDataSourceTest {

    private val page = ChartPageQuery.Data(
        ChartPageQuery.Page(
            pageInfo = ChartPageQuery.PageInfo(hasNextPage = true),
            media = listOf(ChartPageQuery.Medium("Media", fields(id = 1)), null),
        ),
    )

    @Test
    fun givesTheCardsAndSkipsWhatAniListLeavesOut() = runTest {
        val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
        client.enqueueTestResponse(trending(page = 1, Optional.present(false)), page)

        val answer = ApolloDiscoverRemoteDataSource(client).chart(Chart.TRENDING_ANIME, page = 1, showAdult = false)

        assertEquals(CataloguePage(listOf(CatalogueItem.Media(card(1))), hasNextPage = true), answer.getOrThrow())
    }

    /** The transport answers only the query it knows, by its variables. */
    @Test
    fun trendingAsksForAnimeByTrendAndLeavesAdultOnesOut() = runTest {
        val client = ApolloClient.Builder().networkTransport(MapTestNetworkTransport()).build()
        val remote = ApolloDiscoverRemoteDataSource(client)
        client.registerTestResponse(trending(page = 2, Optional.present(false)), page)
        client.registerTestResponse(trending(page = 3, Optional.absent()), page)

        assertEquals(true, remote.chart(Chart.TRENDING_ANIME, page = 2, showAdult = false).isSuccess)
        assertEquals(true, remote.chart(Chart.TRENDING_ANIME, page = 3, showAdult = true).isSuccess)
        assertEquals(false, remote.chart(Chart.TRENDING_ANIME, page = 3, showAdult = false).isSuccess)
    }

    /** An argument that isn't in the query as it is here isn't sent, so a manga Chart names no format. */
    @Test
    fun everyChartAsksForItsOwnMediaInItsOwnOrder() = runTest {
        val trending = listOf(MediaSort.TRENDING_DESC, MediaSort.POPULARITY_DESC)
        val popular = listOf(MediaSort.POPULARITY_DESC)
        val scored = listOf(MediaSort.SCORE_DESC)
        val queries = mapOf(
            Chart.TRENDING_ANIME to query(MediaType.ANIME, trending),
            Chart.TRENDING_MANGA to query(MediaType.MANGA, trending),
            Chart.POPULAR_ANIME to query(MediaType.ANIME, popular),
            Chart.POPULAR_MANGA to query(MediaType.MANGA, popular),
            Chart.POPULAR_MANHWA to query(MediaType.MANGA, popular).copy(country = Optional.present("KR")),
            Chart.TOP_100_ANIME to query(MediaType.ANIME, scored),
            Chart.TOP_100_MANGA to query(MediaType.MANGA, scored),
        )

        assertEquals(Chart.entries.toSet(), queries.keys)
        for ((chart, query) in queries) {
            val client = ApolloClient.Builder().networkTransport(MapTestNetworkTransport()).build()
            client.registerTestResponse(query, page)
            val answer = ApolloDiscoverRemoteDataSource(client).chart(chart, page = 1, showAdult = false)
            assertEquals(true, answer.isSuccess, "$chart")
        }
    }

    @Test
    fun aSeasonAsksForEveryFormatButMusicByPopularity() = runTest {
        val client = ApolloClient.Builder().networkTransport(MapTestNetworkTransport()).build()
        val query = query(MediaType.ANIME, listOf(MediaSort.POPULARITY_DESC)).copy(
            season = Optional.present(MediaSeason.WINTER),
            seasonYear = Optional.present(2027),
            formats = Optional.present(
                listOf(
                    MediaFormat.TV,
                    MediaFormat.TV_SHORT,
                    MediaFormat.MOVIE,
                    MediaFormat.OVA,
                    MediaFormat.ONA,
                    MediaFormat.SPECIAL,
                ),
            ),
        )
        client.registerTestResponse(query, page)

        val answer = ApolloDiscoverRemoteDataSource(client)
            .season(Season(ModelSeason.WINTER, 2027), page = 1, showAdult = false)

        assertEquals(true, answer.isSuccess)
    }

    /** The transport answers only the query it knows, by its variables: none is null, and an adult filter is false. */
    @Test
    fun aSearchForMediaAsksForTheBestMatchesOfItsType() = runTest {
        val client = ApolloClient.Builder().networkTransport(MapTestNetworkTransport()).build()
        val remote = ApolloDiscoverRemoteDataSource(client)
        val found = MediaSearchQuery.Data(
            MediaSearchQuery.Page(
                pageInfo = MediaSearchQuery.PageInfo(hasNextPage = true),
                media = listOf(MediaSearchQuery.Medium("Media", fields(id = 1)), null),
            ),
        )
        val query = MediaSearchQuery(
            page = 2,
            search = "cowboy bebop",
            type = MediaType.MANGA,
            sort = listOf(MediaSort.SEARCH_MATCH),
            isAdult = Optional.present(false),
        )
        client.registerTestResponse(query, found)
        client.registerTestResponse(query.copy(page = 3, isAdult = Optional.absent()), found)

        val answer = remote.searchMedia(ModelType.MANGA, "cowboy bebop", page = 2, showAdult = false)

        assertEquals(CataloguePage(listOf(CatalogueItem.Media(card(1))), hasNextPage = true), answer.getOrThrow())
        assertEquals(true, remote.searchMedia(ModelType.MANGA, "cowboy bebop", 3, showAdult = true).isSuccess)
    }

    @Test
    fun aSearchForPeopleAsksForTheirKind() = runTest {
        val client = ApolloClient.Builder().networkTransport(MapTestNetworkTransport()).build()
        val remote = ApolloDiscoverRemoteDataSource(client)
        val character = CharacterSearchQuery.Character(
            "Character",
            CharacterCardFields(id = 1, name = null, image = null),
        )
        client.registerTestResponse(
            CharacterSearchQuery(page = 2, search = "kana"),
            CharacterSearchQuery.Data(
                CharacterSearchQuery.Page(CharacterSearchQuery.PageInfo(hasNextPage = true), listOf(character, null)),
            ),
        )
        val staff = StaffSearchQuery.Staff("Staff", StaffCardFields(id = 1, name = null, image = null))
        client.registerTestResponse(
            StaffSearchQuery(page = 1, search = "kana"),
            StaffSearchQuery.Data(StaffSearchQuery.Page(StaffSearchQuery.PageInfo(hasNextPage = false), listOf(staff))),
        )
        val studio = StudioSearchQuery.Studio("Studio", StudioCardFields(id = 1, name = "Kana Works"))
        client.registerTestResponse(
            StudioSearchQuery(page = 1, search = "kana"),
            StudioSearchQuery.Data(StudioSearchQuery.Page(pageInfo = null, listOf(studio))),
        )

        assertEquals(
            peoplePage(PersonCard(PersonKind.CHARACTER, 1, PersonName()), hasNextPage = true),
            remote.searchPeople(PersonKind.CHARACTER, "kana", page = 2).getOrThrow(),
        )
        assertEquals(
            peoplePage(PersonCard(PersonKind.STAFF, 1, PersonName()), hasNextPage = false),
            remote.searchPeople(PersonKind.STAFF, "kana", page = 1).getOrThrow(),
        )
        assertEquals(
            peoplePage(PersonCard(PersonKind.STUDIO, 1, PersonName(full = "Kana Works")), hasNextPage = false),
            remote.searchPeople(PersonKind.STUDIO, "kana", page = 1).getOrThrow(),
        )
    }

    @Test
    fun anAnswerWithoutThePageIsAFailureAndNotAnEmptyChart() = runTest {
        val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
        client.enqueueTestResponse(trending(page = 1, Optional.present(false)), ChartPageQuery.Data(Page = null))

        val answer = ApolloDiscoverRemoteDataSource(client).chart(Chart.TRENDING_ANIME, page = 1, showAdult = false)

        assertIs<AppError.Unknown>(answer.exceptionOrNull())
    }

    @Test
    fun failsWithAnAppError() = runTest {
        val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
        client.enqueueTestNetworkError()

        val answer = ApolloDiscoverRemoteDataSource(client).chart(Chart.TRENDING_ANIME, page = 1, showAdult = false)

        assertIs<AppError.Network>(answer.exceptionOrNull())
    }

    private fun trending(page: Int, isAdult: Optional<Boolean?>) =
        query(MediaType.ANIME, listOf(MediaSort.TRENDING_DESC, MediaSort.POPULARITY_DESC))
            .copy(page = page, isAdult = isAdult)

    private fun query(type: MediaType, sort: List<MediaSort>) =
        ChartPageQuery(page = 1, type = type, sort = sort, isAdult = Optional.present(false))

    private fun peoplePage(person: PersonCard, hasNextPage: Boolean) =
        CataloguePage(listOf(CatalogueItem.Person(person)), hasNextPage)

    /** What AniList says of [card]. */
    private fun fields(id: Int) = MediaCardFields(
        id = id,
        type = MediaType.ANIME,
        format = null,
        status = null,
        isAdult = false,
        title = MediaCardFields.Title(romaji = "Title $id", english = null, native = null),
        coverImage = null,
        episodes = null,
        chapters = null,
        volumes = null,
        startDate = null,
        weightedScore = null,
        genres = null,
        nextAiringEpisode = null,
    )
}
