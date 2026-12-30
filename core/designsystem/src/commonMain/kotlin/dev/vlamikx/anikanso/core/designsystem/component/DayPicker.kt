// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// Material's date picker is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@file:OptIn(ExperimentalMaterial3Api::class)

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.cancel
import dev.vlamikx.anikanso.core.designsystem.generated.resources.ok
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.days

/**
 * A dialog that picks one day, from a calendar or typed. It opens at the month of [opensAt], which is picked already if
 * [isPicked]. [onPick] gets the day on "OK", and [onDismiss] runs when the dialog is left without one.
 */
@Composable
fun DayPicker(
    opensAt: LocalDate,
    isPicked: Boolean,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberDayPickerState(opensAt, isPicked)
    val picked = state.selectedDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { picked?.let { onPick(it.toDay()) } }, enabled = picked != null) {
                Text(stringResource(Res.string.ok))
            }
        },
        modifier = modifier,
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    ) { Calendar(state) }
}

/** It scrolls in a low window, and the buttons stay below it. */
@Composable
private fun ColumnScope.Calendar(state: DatePickerState) =
    DatePicker(state, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))

@Composable
private fun rememberDayPickerState(opensAt: LocalDate, isPicked: Boolean): DatePickerState {
    // The calendar can't open in another year than it has.
    val years = DatePickerDefaults.YearRange
    val day = opensAt.takeIf { it.year in years } ?: LocalDate(opensAt.year.coerceIn(years), 1, 1)
    return rememberDatePickerState(
        initialSelectedDateMillis = day.toMillis().takeIf { isPicked && day == opensAt },
        initialDisplayedMonthMillis = day.toMillis(),
    )
}

// Material counts a day by its first millisecond in UTC, wherever the user is.

private fun LocalDate.toMillis(): Long = toEpochDays().days.inWholeMilliseconds

private fun Long.toDay(): LocalDate = LocalDate.fromEpochDays(this / 1.days.inWholeMilliseconds)

/** What is in the dialog, on a day that is never today. */
@FormFactorPreviews
@Composable
internal fun DayPickerPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Surface(Modifier.wrapContentSize(), DatePickerDefaults.shape, DatePickerDefaults.colors().containerColor) {
                DatePicker(rememberDayPickerState(LocalDate.parse("2019-03-15"), isPicked = true))
            }
        }
    }
}
