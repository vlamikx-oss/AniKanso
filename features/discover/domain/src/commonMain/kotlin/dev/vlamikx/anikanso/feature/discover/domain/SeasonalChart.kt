// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.Season
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * The anime of one [season] that are in one of [formats], in the order of [sort]. By default it is the list that a
 * landing row shows the start of.
 */
data class SeasonalChart(
    val season: Season,
    /** Never empty: AniList would take that for every format. */
    val formats: Set<MediaFormat> = SeasonFormats.toSet(),
    val sort: SeasonSort = SeasonSort.POPULARITY,
) {
    init {
        require(formats.isNotEmpty()) { "A seasonal chart needs a format." }
    }
}

/** The formats a Season is made of: every one an anime has but music videos. */
val SeasonFormats: List<MediaFormat> = listOf(
    MediaFormat.TV,
    MediaFormat.TV_SHORT,
    MediaFormat.MOVIE,
    MediaFormat.OVA,
    MediaFormat.ONA,
    MediaFormat.SPECIAL,
)

/** What comes first in a seasonal chart. */
enum class SeasonSort {
    POPULARITY,
    SCORE,

    /** The first to start. */
    START_DATE,

    /** From A to Z, in the language that titles are shown in. */
    TITLE,
}

/** The first year that has Seasons to pick. Hardly anything is older. */
const val OLDEST_SEASON_YEAR: Int = 1940

/** The Season of today's date, where the device is. */
fun currentSeason(clock: Clock, timeZone: TimeZoneProvider): Season {
    val today = clock.now().toLocalDateTime(timeZone()).date
    return Season.of(today.year, today.month.number)
}

/** The Season whose anime this row shows while [current] is the Season, or null for the row of a Chart. */
fun LandingRow.season(current: Season): Season? = when (this) {
    LandingRow.POPULAR_THIS_SEASON -> current

    LandingRow.UPCOMING_NEXT_SEASON -> current.next()

    // Every row by name, so that a new one has to say where its titles come from.
    LandingRow.TRENDING_ANIME, LandingRow.POPULAR_ANIME, LandingRow.TOP_100_ANIME, LandingRow.TRENDING_MANGA,
    LandingRow.POPULAR_MANGA, LandingRow.POPULAR_MANHWA, LandingRow.TOP_100_MANGA,
    -> null
}
