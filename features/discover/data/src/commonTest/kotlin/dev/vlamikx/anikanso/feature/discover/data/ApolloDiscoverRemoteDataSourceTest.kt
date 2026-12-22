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
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSort
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType
import dev.vlamikx.anikanso.feature.discover.data.graphql.ChartPageQuery
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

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

    private fun trending(page: Int, isAdult: Optional<Boolean?>) = ChartPageQuery(
        page = page,
        type = MediaType.ANIME,
        sort = listOf(MediaSort.TRENDING_DESC, MediaSort.POPULARITY_DESC),
        isAdult = isAdult,
    )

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
