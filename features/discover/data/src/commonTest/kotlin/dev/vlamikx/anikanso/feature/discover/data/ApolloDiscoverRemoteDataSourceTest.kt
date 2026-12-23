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
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSeason
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSort
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType
import dev.vlamikx.anikanso.feature.discover.data.graphql.ChartPageQuery
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import dev.vlamikx.anikanso.core.model.MediaSeason as ModelSeason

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
