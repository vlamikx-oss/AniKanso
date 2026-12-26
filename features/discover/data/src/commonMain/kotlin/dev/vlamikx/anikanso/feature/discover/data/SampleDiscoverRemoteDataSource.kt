// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CATALOGUE_PAGE_SIZE
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleMedia
import dev.vlamikx.anikanso.feature.discover.domain.LibraryFilter
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first

/** Answers from the invented catalogue of the Offline sample, at once and always (ADR-0070). No test uses it. */
@Inject
internal class SampleDiscoverRemoteDataSource(private val sample: SampleData, private val database: AppDatabase) :
    DiscoverRemoteDataSource {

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

    override suspend fun season(list: SeasonList, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> {
        val titles = sample.media.filter { it.season == list.season && it.card.format in list.formats }
        return Result.success(titles.sortedWith(list.order.comparator()).page(page, showAdult))
    }

    override suspend fun searchMedia(
        search: MediaSearch,
        page: Int,
        showAdult: Boolean,
        lane: Lane,
    ): Result<CataloguePage> {
        // The sample's AniList accepts every edit at once, so its Library is the device's.
        val library = database.libraryDao().statuses().first().map { it.mediaId }.toSet()
        val found = sample.media.filter { media ->
            val title = media.card.title
            media.card.type == search.type &&
                listOf(title.romaji, title.english, title.native).match(search.query) &&
                search.filters.match(media) &&
                search.filters.matchLibrary(media.card.id in library)
        }
        return Result.success(found.sortedWith(search.order.comparator()).page(page, showAdult))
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

    override suspend fun genres(lane: Lane): Result<List<String>> = Result.success(sample.genres)

    override suspend fun tags(lane: Lane): Result<List<StoredTag>> =
        Result.success(sample.tags.map { StoredTag(it.name, it.category, it.isAdult) })
}

/** Whether every word of [query] is in one of these names. */
private fun List<String?>.match(query: String): Boolean =
    query.split(" ").all { word -> any { it?.contains(word, ignoreCase = true) == true } }

/** As AniList filters: any of the formats and statuses, and every genre and tag, but none of the excluded ones. */
private fun SearchFilters.match(media: SampleMedia): Boolean {
    val card = media.card
    return (formats.isEmpty() || card.format in formats) &&
        (statuses.isEmpty() || card.status in statuses) &&
        matchYear(card.startYear) &&
        card.genres.containsAll(genres) &&
        media.tags.containsAll(tags) &&
        card.genres.none { it in excludedGenres } &&
        media.tags.none { it in excludedTags } &&
        (country == null || media.country == country?.code)
}

private fun SearchFilters.matchLibrary(isInLibrary: Boolean): Boolean = when (library) {
    LibraryFilter.ONLY -> isInLibrary
    LibraryFilter.HIDE -> !isInLibrary
    null -> true
}

private fun SearchFilters.matchYear(year: Int?): Boolean =
    if (year == null) fromYear == null && toYear == null else year in (fromYear ?: year)..(toYear ?: year)

/** The sample can't tell a better match from a worse one. */
private fun MediaOrder.comparator(): Comparator<SampleMedia> = when (this) {
    MediaOrder.RELEVANCE, MediaOrder.POPULARITY -> MostPopular
    MediaOrder.SCORE -> BestScored
    MediaOrder.TRENDING -> MostTrending
    MediaOrder.NEWEST -> Newest
    MediaOrder.START_DATE -> Newest.reversed()
    MediaOrder.TITLE_ROMAJI -> byTitle(TitleLanguage.ROMAJI)
    MediaOrder.TITLE_ENGLISH -> byTitle(TitleLanguage.ENGLISH)
    MediaOrder.TITLE_NATIVE -> byTitle(TitleLanguage.NATIVE)
}

private fun byTitle(language: TitleLanguage) = compareBy<SampleMedia> { it.card.title.shownIn(language).lowercase() }

private fun List<SampleMedia>.page(number: Int, showAdult: Boolean): CataloguePage =
    filter { showAdult || !it.card.isAdult }.map { CatalogueItem.Media(it.card) }.page(number)

private fun List<CatalogueItem>.page(number: Int): CataloguePage {
    val pages = chunked(CATALOGUE_PAGE_SIZE)
    return CataloguePage(items = pages.getOrNull(number - 1).orEmpty(), hasNextPage = number < pages.size)
}

private val MostPopular = compareByDescending(SampleMedia::popularity)
private val MostTrending = compareByDescending(SampleMedia::trending).then(MostPopular)
private val Newest =
    compareByDescending<SampleMedia> { it.card.startYear ?: 0 }.thenByDescending { it.season?.season }.then(MostPopular)
private val BestScored = compareByDescending<SampleMedia> { it.card.weightedScore ?: 0 }.then(MostPopular)
