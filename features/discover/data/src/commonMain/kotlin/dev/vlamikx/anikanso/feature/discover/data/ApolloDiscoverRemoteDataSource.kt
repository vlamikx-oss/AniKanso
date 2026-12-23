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
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSort
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.feature.discover.data.graphql.ChartPageQuery
import dev.zacsweers.metro.Inject
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat as ApiMediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSeason as ApiMediaSeason
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType as ApiMediaType

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloDiscoverRemoteDataSource(private val client: ApolloClient) : DiscoverRemoteDataSource {

    override suspend fun chart(chart: Chart, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> =
        fetch(chart.query(page, showAdult), lane)

    override suspend fun season(season: Season, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> =
        fetch(season.query(page, showAdult), lane)

    private suspend fun fetch(query: ChartPageQuery, lane: Lane): Result<CataloguePage> =
        client.query(query).inLane(lane).executeForData().fold(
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

/** No Chart names a format, so those of manga have the light novels and the one-shots too. */
private fun Chart.query(page: Int, showAdult: Boolean) = ChartPageQuery(
    page = page,
    type = when (type) {
        MediaType.ANIME -> ApiMediaType.ANIME
        MediaType.MANGA -> ApiMediaType.MANGA
    },
    sort = when (this) {
        Chart.TRENDING_ANIME, Chart.TRENDING_MANGA -> listOf(MediaSort.TRENDING_DESC, MediaSort.POPULARITY_DESC)
        Chart.POPULAR_ANIME, Chart.POPULAR_MANGA, Chart.POPULAR_MANHWA -> listOf(MediaSort.POPULARITY_DESC)
        Chart.TOP_100_ANIME, Chart.TOP_100_MANGA -> listOf(MediaSort.SCORE_DESC)
    },
    country = if (this == Chart.POPULAR_MANHWA) Optional.present("KR") else Optional.absent(),
    isAdult = adultFilter(showAdult),
)

private fun Season.query(page: Int, showAdult: Boolean) = ChartPageQuery(
    page = page,
    type = ApiMediaType.ANIME,
    sort = listOf(MediaSort.POPULARITY_DESC),
    // The names of `core:model`'s enums are AniList's own.
    season = Optional.present(ApiMediaSeason.valueOf(season.name)),
    seasonYear = Optional.present(year),
    formats = Optional.present(SeasonFormats.map { ApiMediaFormat.valueOf(it.name) }),
    isAdult = adultFilter(showAdult),
)

/** AniList gives every media when the filter is left out, and the adult ones alone when it is true. */
private fun adultFilter(showAdult: Boolean): Optional<Boolean?> =
    if (showAdult) Optional.absent() else Optional.present(false)
