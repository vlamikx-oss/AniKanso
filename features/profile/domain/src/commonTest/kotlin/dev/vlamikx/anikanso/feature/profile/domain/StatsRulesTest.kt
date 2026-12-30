// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.model.ScoreFormat
import kotlin.test.Test
import kotlin.test.assertEquals

/** The rules as tables of cases: what AniList gives, and what shows. */
class StatsRulesTest {

    @Test
    fun aMeanIsRoundedAndThenReadsAsAScoreDoes() {
        val shown = mapOf(
            ScoreFormat.POINT_100 to listOf(0.4 to null, 76.41 to 76.0, 76.5 to 77.0, 100.0 to 100.0),
            ScoreFormat.POINT_10_DECIMAL to listOf(0.0 to null, 76.41 to 7.6, 79.6 to 8.0),
            ScoreFormat.POINT_10 to listOf(0.0 to null, 79.4 to 7.0, 79.6 to 8.0),
            ScoreFormat.POINT_5 to listOf(0.0 to null, 29.4 to 1.0, 29.5 to 2.0, 76.41 to 4.0, 90.0 to 5.0),
            ScoreFormat.POINT_3 to listOf(0.0 to null, 35.4 to 1.0, 60.4 to 2.0, 60.5 to 3.0),
        )
        assertEquals(ScoreFormat.entries.toSet(), shown.keys)
        for ((format, cases) in shown) {
            for ((mean, expected) in cases) assertEquals(expected, format.shownMean(mean), "$mean in $format")
        }
    }

    @Test
    fun aScoresBucketIsOnTheViewersScaleExceptWithTenths() {
        val cases = listOf(
            ScoreFormat.POINT_100 to 85 to 85.0,
            ScoreFormat.POINT_10_DECIMAL to 85 to 8.5,
            ScoreFormat.POINT_10_DECIMAL to 100 to 10.0,
            ScoreFormat.POINT_10 to 8 to 8.0,
            ScoreFormat.POINT_5 to 4 to 4.0,
            ScoreFormat.POINT_3 to 3 to 3.0,
        )
        for ((bucket, expected) in cases) {
            val (format, key) = bucket
            assertEquals(expected, format.scoreOfBucket(key), "$key in $format")
        }
    }

    @Test
    fun aStandardDeviationIsOnTheScaleOfTheMean() {
        val cases = mapOf(
            ScoreFormat.POINT_100 to Decimal(14, 7),
            ScoreFormat.POINT_10_DECIMAL to Decimal(1, 5),
            ScoreFormat.POINT_10 to Decimal(1, 5),
            ScoreFormat.POINT_5 to Decimal(0, 7),
            ScoreFormat.POINT_3 to Decimal(1, 5),
        )
        assertEquals(ScoreFormat.entries.toSet(), cases.keys)
        for ((format, expected) in cases) assertEquals(expected, format.shownDeviation(14.7), "$format")
    }

    @Test
    fun aStandardDeviationHasOneDecimal() {
        val cases =
            listOf(0.0 to Decimal(0, 0), 12.4 to Decimal(12, 4), 12.35 to Decimal(12, 4), 9.96 to Decimal(10, 0))
        for ((deviation, expected) in cases) assertEquals(expected, deviation.toDecimal(), "$deviation")
    }

    @Test
    fun daysHaveOneDecimal() {
        val cases = listOf(0 to Decimal(0, 0), 71 to Decimal(0, 0), 72 to Decimal(0, 1), 78_350 to Decimal(54, 4))
        for ((minutes, expected) in cases) assertEquals(expected, daysOf(minutes), "$minutes")
    }

    @Test
    fun aListsTimeIsItsTwoLargestUnits() {
        val cases = listOf(
            0 to ListTime(0, 0, 0),
            47 to ListTime(0, 0, 47),
            60 to ListTime(0, 1, 0),
            1_439 to ListTime(0, 23, 59),
            1_440 to ListTime(1, 0, 0),
            4_619 to ListTime(3, 4, 0),
        )
        for ((minutes, expected) in cases) assertEquals(expected, listTimeOf(minutes), "$minutes")
    }

    @Test
    fun aCountIsGroupedByThousandsWithTheLanguagesSeparator() {
        val cases = listOf(0 to "0", 999 to "999", 1_000 to "1,000", 23_950 to "23,950", 1_234_567 to "1,234,567")
        for ((count, expected) in cases) assertEquals(expected, groupedCount(count, separator = ","), "$count")
        assertEquals("2.395", groupedCount(count = 2_395, separator = "."))
    }
}
