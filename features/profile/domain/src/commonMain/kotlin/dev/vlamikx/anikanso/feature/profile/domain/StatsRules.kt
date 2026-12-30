// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.shownScore
import kotlin.math.roundToInt

// How the numbers in the Stats read. The words and the separators around them are the screen's, in its language.

/** What a raw mean, such as 76.41, shows as in this Score format, or null when nothing is scored. */
fun ScoreFormat.shownMean(meanScore: Double): Double? = shownScore(meanScore.roundToInt())

/**
 * The score that a bucket of [TypeStats.scores] stands for. AniList names the buckets on the Viewer's own scale, except
 * out of 10 with tenths, where it says 85 for 8.5.
 */
fun ScoreFormat.scoreOfBucket(key: Int): Double =
    if (this == ScoreFormat.POINT_10_DECIMAL) key / TENTHS.toDouble() else key.toDouble()

/**
 * AniList's standard deviation, which is out of 100, on the scale that the mean beside it shows on. The smileys have no
 * scale to read it on, so theirs is out of 10.
 */
fun ScoreFormat.shownDeviation(standardDeviation: Double): Decimal = when (this) {
    ScoreFormat.POINT_100 -> standardDeviation
    ScoreFormat.POINT_10_DECIMAL, ScoreFormat.POINT_10, ScoreFormat.POINT_3 -> standardDeviation / RAW_PER_POINT
    ScoreFormat.POINT_5 -> standardDeviation / RAW_PER_STAR
}.toDecimal()

/** A number to one decimal, such as 49.4. */
data class Decimal(val whole: Int, val tenth: Int)

/** This number, which isn't negative, rounded to one decimal, for a standard deviation or a mean. */
fun Double.toDecimal(): Decimal = (this * TENTHS).roundToInt().let { Decimal(it / TENTHS, it % TENTHS) }

/** This many minutes in days, to one decimal. */
fun daysOf(minutes: Int): Decimal = (minutes / MINUTES_PER_DAY.toDouble()).toDecimal()

/** A time in a list, such as 3d 4h, whose zero units at the front are left out. */
data class ListTime(val days: Int, val hours: Int, val minutes: Int)

/** This many minutes as its two largest units: the minutes don't count beside days. */
fun listTimeOf(minutes: Int): ListTime {
    val days = minutes / MINUTES_PER_DAY
    return ListTime(
        days = days,
        hours = minutes % MINUTES_PER_DAY / MINUTES_PER_HOUR,
        minutes = if (days > 0) 0 else minutes % MINUTES_PER_HOUR,
    )
}

/** This [count], which isn't negative, with [separator] between its thousands, such as 2,395. */
fun groupedCount(count: Int, separator: String): String =
    count.toString().reversed().chunked(DIGITS_PER_GROUP).joinToString(separator.reversed()).reversed()

private const val TENTHS = 10
private const val RAW_PER_POINT = 10
private const val RAW_PER_STAR = 20
private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
private const val DIGITS_PER_GROUP = 3
