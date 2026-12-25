// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

/** By the user's region: Java knows no setting of its own for it. An "a" in the pattern is AM or PM. */
@Composable
@ReadOnlyComposable
actual fun uses24HourClock(): Boolean {
    val pattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
        null,
        FormatStyle.SHORT,
        IsoChronology.INSTANCE,
        Locale.getDefault(Locale.Category.FORMAT),
    )
    return 'a' !in pattern
}
