// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.CATALOGUE_PAGE_SIZE
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonKind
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

    override suspend fun searchMedia(
        type: MediaType,
        query: String,
        page: Int,
        showAdult: Boolean,
        lane: Lane,
    ): Result<CataloguePage> {
        val found = sample.media.filter { media ->
            val title = media.card.title
            media.card.type == type && listOf(title.romaji, title.english, title.native).match(query)
        }
        return Result.success(found.sortedWith(MostPopular).page(page, showAdult))
    }

    override suspend fun searchPeople(kind: PersonKind, query: String, page: Int, lane: Lane): Result<CataloguePage> {
        val people = when (kind) {
            PersonKind.CHARACTER -> sample.characters
            PersonKind.STAFF -> sample.staff
            PersonKind.STUDIO -> sample.studios
        }
        val found = people.filter { listOf(it.name.full, it.name.native).match(query) }
        return Result.success(found.map { CatalogueItem.Person(it) }.page(page))
    }
}

/** Whether every word of [query] is in one of these names. */
private fun List<String?>.match(query: String): Boolean =
    query.split(" ").all { word -> any { it?.contains(word, ignoreCase = true) == true } }

private fun List<SampleMedia>.page(number: Int, showAdult: Boolean): CataloguePage =
    filter { showAdult || !it.card.isAdult }.map { CatalogueItem.Media(it.card) }.page(number)

private fun List<CatalogueItem>.page(number: Int): CataloguePage {
    val pages = chunked(CATALOGUE_PAGE_SIZE)
    return CataloguePage(items = pages.getOrNull(number - 1).orEmpty(), hasNextPage = number < pages.size)
}

private val MostPopular = compareByDescending(SampleMedia::popularity)
private val MostTrending = compareByDescending(SampleMedia::trending).then(MostPopular)
private val BestScored = compareByDescending<SampleMedia> { it.card.weightedScore ?: 0 }.then(MostPopular)
