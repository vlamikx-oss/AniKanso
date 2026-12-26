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
import dev.vlamikx.anikanso.core.network.graphql.type.MediaStatus
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType
import dev.vlamikx.anikanso.feature.discover.data.graphql.CharacterSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.ChartPageQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.GenreCollectionQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.MediaSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.MediaTagCollectionQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.StaffSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.StudioSearchQuery
import dev.vlamikx.anikanso.feature.discover.domain.Country
import dev.vlamikx.anikanso.feature.discover.domain.LibraryFilter
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SeasonFormats
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import dev.vlamikx.anikanso.core.model.MediaFormat as ModelFormat
import dev.vlamikx.anikanso.core.model.MediaSeason as ModelSeason
import dev.vlamikx.anikanso.core.model.MediaStatus as ModelStatus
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
            .season(
                SeasonList(Season(ModelSeason.WINTER, 2027), SeasonFormats, MediaOrder.POPULARITY),
                page = 1,
                showAdult = false,
            )

        assertEquals(true, answer.isSuccess)
    }

    @Test
    fun aSeasonIsAskedForInTheFormatsAndTheOrderItIsShownIn() = runTest {
        val client = ApolloClient.Builder().networkTransport(MapTestNetworkTransport()).build()
        val remote = ApolloDiscoverRemoteDataSource(client)
        val query = query(MediaType.ANIME, listOf(MediaSort.START_DATE)).copy(
            season = Optional.present(MediaSeason.FALL),
            seasonYear = Optional.present(1998),
            formats = Optional.present(listOf(MediaFormat.TV, MediaFormat.OVA)),
        )
        client.registerTestResponse(query, page)
        val formats = listOf(ModelFormat.TV, ModelFormat.OVA)
        val list = SeasonList(Season(ModelSeason.FALL, 1998), formats, MediaOrder.START_DATE)

        assertEquals(true, remote.season(list, page = 1, showAdult = false).isSuccess)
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
            search = Optional.present("cowboy bebop"),
            type = MediaType.MANGA,
            sort = listOf(MediaSort.SEARCH_MATCH),
            isAdult = Optional.present(false),
        )
        client.registerTestResponse(query, found)
        client.registerTestResponse(query.copy(page = 3, isAdult = Optional.absent()), found)

        val search = MediaSearch(ModelType.MANGA, "cowboy bebop", SearchFilters(), MediaOrder.RELEVANCE)
        val answer = remote.searchMedia(search, page = 2, showAdult = false)

        assertEquals(CataloguePage(listOf(CatalogueItem.Media(card(1))), hasNextPage = true), answer.getOrThrow())
        assertEquals(true, remote.searchMedia(search, page = 3, showAdult = true).isSuccess)
    }

    /** The transport answers only the query it knows, so a filter that isn't set isn't sent, not even as null. */
    @Test
    fun eachFilterIsAnArgumentOfItsOwn() = runTest {
        val all = MediaSearchQuery(
            page = 1,
            type = MediaType.ANIME,
            sort = listOf(MediaSort.POPULARITY_DESC),
            isAdult = Optional.present(false),
        )
        val filters = mapOf(
            SearchFilters() to all,
            SearchFilters(formats = setOf(ModelFormat.TV, ModelFormat.MOVIE)) to
                all.copy(formats = Optional.present(listOf(MediaFormat.TV, MediaFormat.MOVIE))),
            SearchFilters(statuses = setOf(ModelStatus.NOT_YET_RELEASED, ModelStatus.HIATUS)) to
                all.copy(statuses = Optional.present(listOf(MediaStatus.NOT_YET_RELEASED, MediaStatus.HIATUS))),
            SearchFilters(fromYear = 2010) to all.copy(startsAfter = Optional.present(20091231)),
            SearchFilters(toYear = 2019) to all.copy(startsBefore = Optional.present(20200000)),
            SearchFilters(fromYear = 2015, toYear = 2015) to
                all.copy(startsAfter = Optional.present(20141231), startsBefore = Optional.present(20160000)),
            SearchFilters(genres = setOf("Drama", "Slice of Life")) to
                all.copy(genres = Optional.present(listOf("Drama", "Slice of Life"))),
            SearchFilters(tags = setOf("Food")) to all.copy(tags = Optional.present(listOf("Food"))),
            SearchFilters(excludedGenres = setOf("Drama")) to
                all.copy(excludedGenres = Optional.present(listOf("Drama"))),
            SearchFilters(excludedTags = setOf("Food")) to
                all.copy(excludedTags = Optional.present(listOf("Food"))),
            SearchFilters(country = Country.JAPAN) to all.copy(country = Optional.present("JP")),
            SearchFilters(country = Country.SOUTH_KOREA) to all.copy(country = Optional.present("KR")),
            SearchFilters(country = Country.CHINA) to all.copy(country = Optional.present("CN")),
            SearchFilters(country = Country.TAIWAN) to all.copy(country = Optional.present("TW")),
            SearchFilters(library = LibraryFilter.ONLY) to all.copy(onList = Optional.present(true)),
            SearchFilters(library = LibraryFilter.HIDE) to all.copy(onList = Optional.present(false)),
        )

        for ((filter, query) in filters) {
            assertSends(query, MediaSearch(ModelType.ANIME, query = "", filter, MediaOrder.POPULARITY))
        }
    }

    @Test
    fun eachOrderIsOneSort() = runTest {
        val sorts = mapOf(
            MediaOrder.RELEVANCE to MediaSort.SEARCH_MATCH,
            MediaOrder.POPULARITY to MediaSort.POPULARITY_DESC,
            MediaOrder.SCORE to MediaSort.SCORE_DESC,
            MediaOrder.TRENDING to MediaSort.TRENDING_DESC,
            MediaOrder.NEWEST to MediaSort.START_DATE_DESC,
            MediaOrder.START_DATE to MediaSort.START_DATE,
            MediaOrder.TITLE_ROMAJI to MediaSort.TITLE_ROMAJI,
            MediaOrder.TITLE_ENGLISH to MediaSort.TITLE_ENGLISH,
            MediaOrder.TITLE_NATIVE to MediaSort.TITLE_NATIVE,
        )

        assertEquals(MediaOrder.entries.toSet(), sorts.keys)
        for ((order, sort) in sorts) {
            val query = MediaSearchQuery(
                page = 1,
                search = Optional.present("bebop"),
                type = MediaType.ANIME,
                sort = listOf(sort),
                isAdult = Optional.present(false),
            )
            assertSends(query, MediaSearch(ModelType.ANIME, "bebop", SearchFilters(), order))
        }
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
    fun givesTheGenresAndTheTagsThatAniListHas() = runTest {
        val client = ApolloClient.Builder().networkTransport(MapTestNetworkTransport()).build()
        val remote = ApolloDiscoverRemoteDataSource(client)
        client.registerTestResponse(GenreCollectionQuery(), GenreCollectionQuery.Data(listOf("Action", null, "Drama")))
        val tags = listOf(tag("Food", "Theme-Arts", isAdult = false), null, tag("Unsorted", null, isAdult = null))
        client.registerTestResponse(MediaTagCollectionQuery(), MediaTagCollectionQuery.Data(tags))

        assertEquals(listOf("Action", "Drama"), remote.genres().getOrThrow())
        assertEquals(
            // One that AniList says nothing about is adult to be safe.
            listOf(StoredTag("Food", "Theme-Arts", isAdult = false), StoredTag("Unsorted", "", isAdult = true)),
            remote.tags().getOrThrow(),
        )
    }

    /** They would be kept for a week. */
    @Test
    fun noGenresOrTagsAtAllIsAFailure() = runTest {
        val client = ApolloClient.Builder().networkTransport(MapTestNetworkTransport()).build()
        val remote = ApolloDiscoverRemoteDataSource(client)
        client.registerTestResponse(GenreCollectionQuery(), GenreCollectionQuery.Data(emptyList()))
        client.registerTestResponse(MediaTagCollectionQuery(), MediaTagCollectionQuery.Data(null))

        assertIs<AppError.Unknown>(remote.genres().exceptionOrNull())
        assertIs<AppError.Unknown>(remote.tags().exceptionOrNull())
    }

    @Test
    fun failsWithAnAppError() = runTest {
        val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
        client.enqueueTestNetworkError()

        val answer = ApolloDiscoverRemoteDataSource(client).chart(Chart.TRENDING_ANIME, page = 1, showAdult = false)

        assertIs<AppError.Network>(answer.exceptionOrNull())
    }

    private suspend fun assertSends(query: MediaSearchQuery, search: MediaSearch) {
        val client = ApolloClient.Builder().networkTransport(MapTestNetworkTransport()).build()
        client.registerTestResponse(query, MediaSearchQuery.Data(MediaSearchQuery.Page(null, emptyList())))

        val answer = ApolloDiscoverRemoteDataSource(client).searchMedia(search, page = 1, showAdult = false)

        assertEquals(true, answer.isSuccess, "$search")
    }

    private fun tag(name: String, category: String?, isAdult: Boolean?) =
        MediaTagCollectionQuery.MediaTagCollection(name, category, isAdult)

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
