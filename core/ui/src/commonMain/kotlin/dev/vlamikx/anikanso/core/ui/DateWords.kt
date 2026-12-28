// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import dev.vlamikx.anikanso.core.model.PartialDate
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.date_day
import dev.vlamikx.anikanso.core.resources.generated.resources.date_day_of_year
import dev.vlamikx.anikanso.core.resources.generated.resources.date_month
import dev.vlamikx.anikanso.core.resources.generated.resources.months_short
import dev.vlamikx.anikanso.core.resources.generated.resources.time_am
import dev.vlamikx.anikanso.core.resources.generated.resources.time_pm
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

// Dates in the app's own words, so that they are in its language where the device's is another one.

/** Such as "Oct 2, 2026", "Oct 2026" or "2026", by what is known of the date. */
@Composable
fun PartialDate.inWords(): String {
    val monthName = month?.let { stringArrayResource(Res.array.months_short).getOrNull(it - 1) }
    val day = day
    return when {
        monthName == null -> year.toString()
        day == null -> stringResource(Res.string.date_month, monthName, year)
        else -> stringResource(Res.string.date_day, monthName, day, year)
    }
}

/**
 * Such as "Oct 2, 2026" or, without the year, "Oct 2" or "Oct", by what is known of the date. Null when that says nothing,
 * as a day of no month.
 */
@Composable
fun PersonDate.inWords(): String? {
    val day = day
    year?.let { return PartialDate(it, month, day).inWords() }
    val monthName = month?.let { stringArrayResource(Res.array.months_short).getOrNull(it - 1) } ?: return null
    return if (day == null) monthName else stringResource(Res.string.date_day_of_year, monthName, day)
}

/** Such as "21:05", or "9:05 PM" where the clock has [12 hours][is24Hour]. */
@Composable
fun LocalTime.inWords(is24Hour: Boolean = uses24HourClock()): String {
    val minutes = minute.toString().padStart(2, '0')
    if (is24Hour) return "${hour.toString().padStart(2, '0')}:$minutes"
    // There is no 0 on such a clock: the hours after midnight and noon are the twelfth.
    val hourOfHalf = (hour + HALF_DAY - 1) % HALF_DAY + 1
    return stringResource(if (hour < HALF_DAY) Res.string.time_am else Res.string.time_pm, hourOfHalf, minutes)
}

/** Whether the device shows the time with 24 hours. */
@Composable
@ReadOnlyComposable
expect fun uses24HourClock(): Boolean

private const val HALF_DAY = 12
