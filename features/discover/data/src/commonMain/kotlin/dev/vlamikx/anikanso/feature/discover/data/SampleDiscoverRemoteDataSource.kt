// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.CATALOGUE_PAGE_SIZE
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleMedia
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import dev.zacsweers.metro.Inject

/** Answers from the invented catalogue of the Offline sample, at once and always (ADR-0070). No test uses it. */
@Inject
internal class SampleDiscoverRemoteDataSource(private val sample: SampleData) : DiscoverRemoteDataSource {

    override suspend fun chart(chart: Chart, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> {
        val pages = when (chart) {
            Chart.TRENDING_ANIME -> sample.media.filter { it.card.type == MediaType.ANIME }.sortedWith(MostTrending)
        }.filter { showAdult || !it.card.isAdult }.chunked(CATALOGUE_PAGE_SIZE)
        return Result.success(
            CataloguePage(
                items = pages.getOrNull(page - 1).orEmpty().map { CatalogueItem.Media(it.card) },
                hasNextPage = page < pages.size,
            ),
        )
    }
}

private val MostTrending = compareByDescending(SampleMedia::trending).thenByDescending(SampleMedia::popularity)
