// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

/** By the user's region: Java knows no setting of its own for it. */
@Composable
@ReadOnlyComposable
actual fun uses24HourClock(): Boolean = uses24HourClock(Locale.getDefault(Locale.Category.FORMAT))

/** "h" and "K" count the hours of half a day. Text in quotes, such as the "h" of "14 h 30", is no part of the pattern. */
internal fun uses24HourClock(locale: Locale): Boolean {
    val pattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
        null,
        FormatStyle.SHORT,
        IsoChronology.INSTANCE,
        locale,
    )
    return pattern.replace(Quoted, "").none { it == 'h' || it == 'K' }
}

private val Quoted = Regex("'[^']*'")
