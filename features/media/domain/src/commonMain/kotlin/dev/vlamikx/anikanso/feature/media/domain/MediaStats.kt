// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.shownScore

/**
 * How AniList's users receive a title: its [rankings], in AniList's order, and how many Libraries have it with each
 * status and each score. What nobody has is left out. The [scores] are what [scoreFormat] shows, the lowest first.
 */
data class MediaStats(
    val rankings: List<MediaRanking> = emptyList(),
    val statuses: Map<MediaListStatus, Int> = emptyMap(),
    val scores: List<ScoreCount> = emptyList(),
    val scoreFormat: ScoreFormat = ScoreFormat.POINT_100,
) {
    val isEmpty: Boolean get() = rankings.isEmpty() && statuses.isEmpty() && scores.isEmpty()
}

/** The title is number [rank] by what [kind] says, among those of the [period]. */
data class MediaRanking(val rank: Int, val kind: RankingKind, val period: RankingPeriod)

/** What a ranking goes by: the scores, or the number of Libraries. */
enum class RankingKind { RATED, POPULAR }

/** Which titles a ranking is among. */
sealed interface RankingPeriod {
    data object AllTime : RankingPeriod

    data class OfYear(val year: Int) : RankingPeriod

    data class OfSeason(val season: Season) : RankingPeriod
}

/** How many people gave a [score], as a Score format shows it. */
data class ScoreCount(val score: Double, val count: Int)

/**
 * How many people gave each score of [format], the lowest first, from how many gave each raw score. Raw scores that show
 * as the same one count together, and a score that nobody gave is left out.
 */
fun Map<Int, Int>.shownIn(format: ScoreFormat): List<ScoreCount> = entries
    .filter { (_, count) -> count > 0 }
    .mapNotNull { (raw, count) -> format.shownScore(raw)?.let { ScoreCount(it, count) } }
    .groupingBy { it.score }
    .fold(0) { sum, scored -> sum + scored.count }
    .map { (score, count) -> ScoreCount(score, count) }
    .sortedBy { it.score }
