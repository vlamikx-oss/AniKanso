// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.feature.media.domain.MediaRanking
import dev.vlamikx.anikanso.feature.media.domain.MediaStats
import dev.vlamikx.anikanso.feature.media.domain.RankingKind
import dev.vlamikx.anikanso.feature.media.domain.RankingPeriod
import dev.vlamikx.anikanso.feature.media.domain.shownIn
import kotlinx.serialization.Serializable

/**
 * How AniList ranks a title, and in how many Libraries it has each status and each score, as AniList gives them and as
 * the database keeps them. The scores are raw: 10, 20 and so on to 100.
 */
@Serializable
internal data class StoredStats(
    val statuses: Map<MediaListStatus, Int> = emptyMap(),
    val scores: Map<Int, Int> = emptyMap(),
    val rankings: List<StoredRanking> = emptyList(),
)

/** One of the title's places: of [year], of its [season] if there is one, or of [all time][isAllTime]. */
@Serializable
internal data class StoredRanking(
    val rank: Int,
    val kind: RankingKind,
    val isAllTime: Boolean,
    val season: MediaSeason? = null,
    val year: Int? = null,
)

/** The scores in the Viewer's [format]. */
internal fun StoredStats.shownIn(format: ScoreFormat) = MediaStats(
    rankings = rankings.mapNotNull { it.toRanking() },
    statuses = statuses.filterValues { it > 0 },
    scores = scores.shownIn(format),
    scoreFormat = format,
)

/** Null when AniList doesn't say of what time it is. */
private fun StoredRanking.toRanking(): MediaRanking? {
    val year = year
    val season = season
    val period = when {
        isAllTime -> RankingPeriod.AllTime
        year == null -> return null
        season != null -> RankingPeriod.OfSeason(Season(season, year))
        else -> RankingPeriod.OfYear(year)
    }
    return MediaRanking(rank, kind, period)
}
