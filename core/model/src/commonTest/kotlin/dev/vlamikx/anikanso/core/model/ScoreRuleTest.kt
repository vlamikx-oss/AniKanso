// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** AniList's tables between the raw score it stores, 0 to 100, and the score each Score format shows. */
class ScoreRuleTest {

    /** The raw scores that a format shows as [shown]. */
    private data class Bucket(val raw: IntRange, val shown: Double)

    private data class Written(val format: ScoreFormat, val shown: Double, val raw: Int)

    private val buckets = mapOf(
        ScoreFormat.POINT_100 to listOf(
            Bucket(1..1, 1.0),
            Bucket(73..73, 73.0),
            Bucket(100..100, 100.0),
        ),
        ScoreFormat.POINT_10_DECIMAL to listOf(
            Bucket(1..1, 0.1),
            Bucket(73..73, 7.3),
            Bucket(85..85, 8.5),
            Bucket(100..100, 10.0),
        ),
        // A raw score under 10 shows as 0, and still is a score.
        ScoreFormat.POINT_10 to listOf(
            Bucket(1..9, 0.0),
            Bucket(10..19, 1.0),
            Bucket(20..29, 2.0),
            Bucket(30..39, 3.0),
            Bucket(40..49, 4.0),
            Bucket(50..59, 5.0),
            Bucket(60..69, 6.0),
            Bucket(70..79, 7.0),
            Bucket(80..89, 8.0),
            Bucket(90..99, 9.0),
            Bucket(100..100, 10.0),
        ),
        ScoreFormat.POINT_5 to listOf(
            Bucket(1..29, 1.0),
            Bucket(30..49, 2.0),
            Bucket(50..69, 3.0),
            Bucket(70..89, 4.0),
            Bucket(90..100, 5.0),
        ),
        ScoreFormat.POINT_3 to listOf(
            Bucket(1..35, 1.0),
            Bucket(36..60, 2.0),
            Bucket(61..100, 3.0),
        ),
    )

    private val written = listOf(
        Written(ScoreFormat.POINT_100, 1.0, 1),
        Written(ScoreFormat.POINT_100, 73.0, 73),
        Written(ScoreFormat.POINT_100, 100.0, 100),
        Written(ScoreFormat.POINT_10_DECIMAL, 0.1, 1),
        Written(ScoreFormat.POINT_10_DECIMAL, 5.7, 57),
        Written(ScoreFormat.POINT_10_DECIMAL, 8.5, 85),
        Written(ScoreFormat.POINT_10_DECIMAL, 10.0, 100),
        Written(ScoreFormat.POINT_10, 1.0, 10),
        Written(ScoreFormat.POINT_10, 7.0, 70),
        Written(ScoreFormat.POINT_10, 10.0, 100),
        Written(ScoreFormat.POINT_5, 1.0, 10),
        Written(ScoreFormat.POINT_5, 2.0, 30),
        Written(ScoreFormat.POINT_5, 3.0, 50),
        Written(ScoreFormat.POINT_5, 4.0, 70),
        Written(ScoreFormat.POINT_5, 5.0, 90),
        Written(ScoreFormat.POINT_3, 1.0, 35),
        Written(ScoreFormat.POINT_3, 2.0, 60),
        Written(ScoreFormat.POINT_3, 3.0, 85),
    )

    @Test
    fun everyRawScoreShowsAsAniListShowsIt() {
        for ((format, rows) in buckets) {
            for (row in rows) {
                for (raw in row.raw) assertEquals(row.shown, format.shownScore(raw), "$raw in $format")
            }
        }
    }

    @Test
    fun aShownScoreIsStoredAsAniListStoresIt() {
        for (case in written) assertEquals(case.raw, case.format.rawScore(case.shown), "$case")
    }

    @Test
    fun aRawZeroIsUnscoredInEveryFormat() {
        for (format in ScoreFormat.entries) assertNull(format.shownScore(0), "$format")
    }

    @Test
    fun clearingAScoreStoresZeroInEveryFormat() {
        for (format in ScoreFormat.entries) assertEquals(0, format.rawScore(null), "$format")
    }
}
