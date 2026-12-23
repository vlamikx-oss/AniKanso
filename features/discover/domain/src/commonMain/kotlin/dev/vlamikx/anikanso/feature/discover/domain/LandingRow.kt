// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaType

/** The rows of the landing, in the order it shows those of a type: the start of a [chart], or of a Season's anime. */
enum class LandingRow(
    val type: MediaType,
    /** The Chart this is the start of, or null for the two rows of a Season. */
    val chart: Chart?,
) {
    TRENDING_ANIME(Chart.TRENDING_ANIME),

    /** The most popular anime of the current Season. */
    POPULAR_THIS_SEASON(MediaType.ANIME, chart = null),

    /** The most popular anime of the Season after it. */
    UPCOMING_NEXT_SEASON(MediaType.ANIME, chart = null),
    POPULAR_ANIME(Chart.POPULAR_ANIME),
    TOP_100_ANIME(Chart.TOP_100_ANIME),

    TRENDING_MANGA(Chart.TRENDING_MANGA),
    POPULAR_MANGA(Chart.POPULAR_MANGA),
    POPULAR_MANHWA(Chart.POPULAR_MANHWA),
    TOP_100_MANGA(Chart.TOP_100_MANGA),
    ;

    constructor(chart: Chart) : this(chart.type, chart)

    companion object {
        /** The rows the landing shows for [type]. */
        fun of(type: MediaType): List<LandingRow> = entries.filter { it.type == type }
    }
}
