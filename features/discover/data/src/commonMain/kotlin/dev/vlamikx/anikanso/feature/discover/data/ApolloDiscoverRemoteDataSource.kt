// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSort
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.feature.discover.data.graphql.ChartPageQuery
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import dev.zacsweers.metro.Inject

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloDiscoverRemoteDataSource(private val client: ApolloClient) : DiscoverRemoteDataSource {

    override suspend fun chart(chart: Chart, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> =
        client.query(chart.query(page, showAdult)).inLane(lane).executeForData().fold(
            onSuccess = { it.toCataloguePage() },
            onFailure = { Result.failure(it) },
        )
}

/**
 * A partial answer may leave out the page, which isn't the same as an empty one: that would replace the titles already
 * stored.
 */
private fun ChartPageQuery.Data.toCataloguePage(): Result<CataloguePage> {
    val media = Page?.media ?: return Result.failure(AppError.Unknown())
    return Result.success(
        CataloguePage(
            items = media.mapNotNull { it?.mediaCardFields?.toMediaCard()?.let(CatalogueItem::Media) },
            hasNextPage = Page.pageInfo?.hasNextPage ?: false,
        ),
    )
}

private fun Chart.query(page: Int, showAdult: Boolean): ChartPageQuery = when (this) {
    Chart.TRENDING_ANIME -> ChartPageQuery(
        page = page,
        type = MediaType.ANIME,
        sort = listOf(MediaSort.TRENDING_DESC, MediaSort.POPULARITY_DESC),
        isAdult = adultFilter(showAdult),
    )
}

/** AniList gives every media when the filter is left out, and the adult ones alone when it is true. */
private fun adultFilter(showAdult: Boolean): Optional<Boolean?> =
    if (showAdult) Optional.absent() else Optional.present(false)
