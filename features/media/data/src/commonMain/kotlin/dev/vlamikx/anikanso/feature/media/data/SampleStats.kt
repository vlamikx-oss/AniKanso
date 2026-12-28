// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleMedia
import dev.vlamikx.anikanso.feature.media.domain.RankingKind
import kotlin.math.abs

/**
 * How the sample's people receive [title]. Its places are the real ones among the sample's titles of its type, its statuses
 * add up to its popularity, and its scores lie around its average. What isn't out yet is only planned.
 */
internal fun SampleData.statsOf(title: SampleMedia): StoredStats {
    if (title.card.status == MediaStatus.NOT_YET_RELEASED) {
        return StoredStats(statuses = mapOf(MediaListStatus.PLANNING to title.popularity))
    }
    val shares = if (title.card.status == MediaStatus.RELEASING) SharesWhileAiring else SharesAfterwards
    val statuses = shares.mapValues { (_, percent) -> title.popularity * percent / PERCENT }
    val scored = statuses.getValue(MediaListStatus.CURRENT) + statuses.getValue(MediaListStatus.COMPLETED)
    return StoredStats(
        statuses = statuses,
        scores = title.card.weightedScore?.let { scoresAround(it, scored) }.orEmpty(),
        rankings = rankingsOf(title),
    )
}

/** How many of [people] gave each raw score, the most near the [average]. */
private fun scoresAround(average: Int, people: Int): Map<Int, Int> {
    val weights = (LOWEST_SCORE..HIGHEST_SCORE step LOWEST_SCORE).associateWith { score ->
        maxOf(1, WIDEST_SPREAD - abs(score - average)).let { it * it }
    }
    val all = weights.values.sum()
    return weights.mapValues { (_, weight) -> (people.toLong() * weight / all).toInt() }
}

private fun SampleData.rankingsOf(title: SampleMedia): List<StoredRanking> {
    val rivals = media.filter { it.card.type == title.card.type }
    val ofYear = rivals.filter { it.card.startYear == title.card.startYear }
    val ofSeason = rivals.filter { it.season == title.season }
    val season = title.season.takeIf { title.card.type == MediaType.ANIME }
    return RankingKind.entries.flatMap { kind ->
        if (kind == RankingKind.RATED && title.card.weightedScore == null) return@flatMap emptyList()
        listOfNotNull(
            StoredRanking(rivals.placeOf(title, kind), kind, isAllTime = true),
            title.card.startYear?.let {
                StoredRanking(ofYear.placeOf(title, kind), kind, isAllTime = false, year = it)
            },
            season?.let { StoredRanking(ofSeason.placeOf(title, kind), kind, isAllTime = false, it.season, it.year) },
        )
    }
}

private fun List<SampleMedia>.placeOf(title: SampleMedia, kind: RankingKind): Int {
    fun SampleMedia.value() = if (kind == RankingKind.RATED) card.weightedScore ?: 0 else popularity
    return 1 + count { it.value() > title.value() }
}

/** In percent. AniList counts who watches again among those who watch. */
private val SharesWhileAiring = mapOf(
    MediaListStatus.CURRENT to 52,
    MediaListStatus.PLANNING to 35,
    MediaListStatus.COMPLETED to 1,
    MediaListStatus.DROPPED to 4,
    MediaListStatus.PAUSED to 8,
)
private val SharesAfterwards = mapOf(
    MediaListStatus.CURRENT to 8,
    MediaListStatus.PLANNING to 26,
    MediaListStatus.COMPLETED to 57,
    MediaListStatus.DROPPED to 4,
    MediaListStatus.PAUSED to 5,
)

private const val PERCENT = 100
private const val LOWEST_SCORE = 10
private const val HIGHEST_SCORE = 100

/** So far from the average, almost nobody gave a score. */
private const val WIDEST_SPREAD = 45
