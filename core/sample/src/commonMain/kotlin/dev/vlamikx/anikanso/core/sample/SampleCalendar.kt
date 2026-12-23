// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.Season
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** The dates the sample needs, around the moment it [started][now]. */
internal class SampleCalendar(val now: Instant, private val timeZone: TimeZone) {

    private val today: LocalDate = dateOf(now)

    val year: Int = today.year
    val season: Season = Season.of(today.year, today.month.number)

    fun dateOf(instant: Instant): LocalDate = instant.toLocalDateTime(timeZone).date

    /** A moment earlier today, [part] of the way from midnight to now. */
    fun earlierToday(part: Double): Instant {
        val midnight = today.atStartOfDayIn(timeZone)
        return midnight + (now - midnight) * part
    }

    /** A moment later today, [part] of the way from now to midnight. */
    fun laterToday(part: Double): Instant {
        val midnight = today.plus(1, DateTimeUnit.DAY).atStartOfDayIn(timeZone)
        return now + (midnight - now) * part
    }

    /** [hour] o'clock, [days] days from today. */
    fun onDay(days: Int, hour: Int): Instant = today.plus(days, DateTimeUnit.DAY).atStartOfDayIn(timeZone) + hour.hours
}
