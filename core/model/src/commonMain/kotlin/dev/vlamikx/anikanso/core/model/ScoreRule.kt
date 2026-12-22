// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

import kotlin.math.roundToInt

// The one rule between the raw score AniList stores, 0 to 100, and what a Score format shows. AniList converts on its
// server; these are its own tables, so the app shows and stores what anilist.co does.

/**
 * What a [raw] score shows as in this format, or null for a raw 0, which is unscored:
 * - out of 100, and out of 10 with tenths, such as 8.5;
 * - out of 10, rounded down, so a raw score under 10 shows as 0 and still is a score;
 * - 1 to 5 stars;
 * - 1 to 3 smileys, from disliked to liked.
 */
fun ScoreFormat.shownScore(raw: Int): Double? {
    if (raw == 0) return null
    return when (this) {
        ScoreFormat.POINT_100 -> raw.toDouble()
        ScoreFormat.POINT_10_DECIMAL -> raw / RAW_PER_POINT.toDouble()
        ScoreFormat.POINT_10 -> (raw / RAW_PER_POINT).toDouble()
        ScoreFormat.POINT_5 -> 1.0 + StarEdges.count { raw >= it }
        ScoreFormat.POINT_3 -> 1.0 + SmileyEdges.count { raw >= it }
    }
}

/**
 * The raw score to store when the Viewer picks [shown] in this format, or clears the score with null. Reading a score
 * and storing it again can lose detail, as a raw 73 shown as 7 would come back as 70, so store only a picked score.
 */
fun ScoreFormat.rawScore(shown: Double?): Int {
    if (shown == null || shown == 0.0) return 0
    return when (this) {
        ScoreFormat.POINT_100 -> shown.roundToInt()
        ScoreFormat.POINT_10_DECIMAL, ScoreFormat.POINT_10 -> (shown * RAW_PER_POINT).roundToInt()
        ScoreFormat.POINT_5 -> StoredStars[shown.toInt() - 1]
        ScoreFormat.POINT_3 -> StoredSmileys[shown.toInt() - 1]
    }
}

private const val RAW_PER_POINT = 10

/** The raw scores from which a score has its second star, its third and so on. */
private val StarEdges = listOf(30, 50, 70, 90)

/** The raw scores from which a score is average, and liked. */
private val SmileyEdges = listOf(36, 61)

private val StoredStars = listOf(10, 30, 50, 70, 90)
private val StoredSmileys = listOf(35, 60, 85)
