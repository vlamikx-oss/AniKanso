// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import com.apollographql.apollo.api.Optional
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSort
import dev.vlamikx.anikanso.feature.discover.data.graphql.ChartPageQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.MediaSearchQuery
import dev.vlamikx.anikanso.feature.discover.domain.LibraryFilter
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat as ApiMediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSeason as ApiMediaSeason
import dev.vlamikx.anikanso.core.network.graphql.type.MediaStatus as ApiMediaStatus
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType as ApiMediaType

private fun MediaType.toApi(): ApiMediaType = when (this) {
    MediaType.ANIME -> ApiMediaType.ANIME
    MediaType.MANGA -> ApiMediaType.MANGA
}

/** No Chart names a format, so those of manga have the light novels and the one-shots too. */
internal fun Chart.query(page: Int, showAdult: Boolean) = ChartPageQuery(
    page = page,
    type = type.toApi(),
    sort = when (this) {
        Chart.TRENDING_ANIME, Chart.TRENDING_MANGA -> listOf(MediaSort.TRENDING_DESC, MediaSort.POPULARITY_DESC)
        Chart.POPULAR_ANIME, Chart.POPULAR_MANGA, Chart.POPULAR_MANHWA -> listOf(MediaSort.POPULARITY_DESC)
        Chart.TOP_100_ANIME, Chart.TOP_100_MANGA -> listOf(MediaSort.SCORE_DESC)
    },
    country = if (this == Chart.POPULAR_MANHWA) Optional.present("KR") else Optional.absent(),
    isAdult = adultFilter(showAdult),
)

internal fun SeasonList.query(page: Int, showAdult: Boolean) = ChartPageQuery(
    page = page,
    type = ApiMediaType.ANIME,
    sort = listOf(order.toApi()),
    // The names of `core:model`'s enums are AniList's own.
    season = Optional.present(ApiMediaSeason.valueOf(season.season.name)),
    seasonYear = Optional.present(season.year),
    formats = Optional.present(formats.map { ApiMediaFormat.valueOf(it.name) }),
    isAdult = adultFilter(showAdult),
)

internal fun MediaSearch.query(page: Int, showAdult: Boolean) = MediaSearchQuery(
    page = page,
    search = Optional.presentIfNotNull(query.ifEmpty { null }),
    type = type.toApi(),
    sort = listOf(order.toApi()),
    formats = filters.formats.map { ApiMediaFormat.valueOf(it.name) }.orAbsent(),
    statuses = filters.statuses.map { ApiMediaStatus.valueOf(it.name) }.orAbsent(),
    startsAfter = Optional.presentIfNotNull(filters.fromYear?.let { lastDayOf(it - 1) }),
    startsBefore = Optional.presentIfNotNull(filters.toYear?.let { beforeAnyDayOf(it + 1) }),
    genres = filters.genres.toList().orAbsent(),
    excludedGenres = filters.excludedGenres.toList().orAbsent(),
    tags = filters.tags.toList().orAbsent(),
    excludedTags = filters.excludedTags.toList().orAbsent(),
    country = Optional.presentIfNotNull(filters.country?.code),
    onList = Optional.presentIfNotNull(filters.library?.let { it == LibraryFilter.ONLY }),
    isAdult = adultFilter(showAdult),
)

private fun MediaOrder.toApi(): MediaSort = when (this) {
    MediaOrder.RELEVANCE -> MediaSort.SEARCH_MATCH
    MediaOrder.POPULARITY -> MediaSort.POPULARITY_DESC
    MediaOrder.SCORE -> MediaSort.SCORE_DESC
    MediaOrder.TRENDING -> MediaSort.TRENDING_DESC
    MediaOrder.NEWEST -> MediaSort.START_DATE_DESC
    MediaOrder.START_DATE -> MediaSort.START_DATE
    MediaOrder.TITLE_ROMAJI -> MediaSort.TITLE_ROMAJI
    MediaOrder.TITLE_ENGLISH -> MediaSort.TITLE_ENGLISH
    MediaOrder.TITLE_NATIVE -> MediaSort.TITLE_NATIVE
}

private fun <T> List<T>.orAbsent(): Optional<List<T>?> = Optional.presentIfNotNull(ifEmpty { null })

// AniList's dates are numbers, such as 20260115, where 0 stands for a month or a day that isn't known. Its two filters
// leave out the date they name, and a title of which only the year is known, such as 20260000, has to pass both.
private fun lastDayOf(year: Int): Int = year * DATE_YEAR + LAST_DAY
private fun beforeAnyDayOf(year: Int): Int = year * DATE_YEAR

private const val DATE_YEAR = 10_000
private const val LAST_DAY = 1231

/** AniList gives every media when the filter is left out, and the adult ones alone when it is true. */
private fun adultFilter(showAdult: Boolean): Optional<Boolean?> =
    if (showAdult) Optional.absent() else Optional.present(false)
