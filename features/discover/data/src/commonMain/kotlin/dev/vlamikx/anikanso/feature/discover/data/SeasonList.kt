// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.discover.domain.SeasonFormats
import dev.vlamikx.anikanso.feature.discover.domain.SeasonSort
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart

/** The anime of a Season as AniList takes it. The [formats] are always in the same order, and never none. */
internal data class SeasonList(val season: Season, val formats: List<MediaFormat>, val order: MediaOrder)

/** What AniList is asked for this Chart for someone who reads titles in [language]. */
internal fun SeasonalChart.list(language: TitleLanguage) = SeasonList(
    season = season,
    formats = SeasonFormats.filter { it in formats },
    order = when (sort) {
        SeasonSort.POPULARITY -> MediaOrder.POPULARITY
        SeasonSort.SCORE -> MediaOrder.SCORE
        SeasonSort.START_DATE -> MediaOrder.START_DATE
        SeasonSort.TITLE -> titleOrder(language)
    },
)
