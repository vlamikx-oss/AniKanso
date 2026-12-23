// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.CATALOGUE_PAGE_SIZE
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleMedia
import dev.zacsweers.metro.Inject

/** Answers from the invented catalogue of the Offline sample, at once and always (ADR-0070). No test uses it. */
@Inject
internal class SampleDiscoverRemoteDataSource(private val sample: SampleData) : DiscoverRemoteDataSource {

    override suspend fun chart(chart: Chart, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> {
        val ofType = sample.media.filter { it.card.type == chart.type }
        val titles = when (chart) {
            Chart.TRENDING_ANIME, Chart.TRENDING_MANGA -> ofType.sortedWith(MostTrending)
            Chart.POPULAR_ANIME, Chart.POPULAR_MANGA -> ofType.sortedWith(MostPopular)
            Chart.POPULAR_MANHWA -> ofType.filter { it.country == "KR" }.sortedWith(MostPopular)
            Chart.TOP_100_ANIME, Chart.TOP_100_MANGA -> ofType.sortedWith(BestScored)
        }
        return Result.success(titles.page(page, showAdult))
    }

    override suspend fun season(season: Season, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> {
        val titles = sample.media.filter { it.season == season && it.card.format in SeasonFormats }
        return Result.success(titles.sortedWith(MostPopular).page(page, showAdult))
    }
}

private fun List<SampleMedia>.page(number: Int, showAdult: Boolean): CataloguePage {
    val pages = filter { showAdult || !it.card.isAdult }.chunked(CATALOGUE_PAGE_SIZE)
    return CataloguePage(
        items = pages.getOrNull(number - 1).orEmpty().map { CatalogueItem.Media(it.card) },
        hasNextPage = number < pages.size,
    )
}

private val MostPopular = compareByDescending(SampleMedia::popularity)
private val MostTrending = compareByDescending(SampleMedia::trending).then(MostPopular)
private val BestScored = compareByDescending<SampleMedia> { it.card.weightedScore ?: 0 }.then(MostPopular)
