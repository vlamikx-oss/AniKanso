// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_not_answering
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_offline
import dev.vlamikx.anikanso.core.resources.generated.resources.log_in
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.cancel
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.log_out
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.log_out_anyway
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.log_out_line
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.log_out_title
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.sync_and_log_out
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.sync_failed
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.syncing
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.unsent_line
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.unsent_logged_out
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.unsent_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** The inside of the dialog that asks whether to log out. It is empty until it is known what there is to lose. */
@Composable
internal fun LogOutScreen(state: LogOutState, onEvent: (LogOutEvent) -> Unit, modifier: Modifier = Modifier) {
    when (state.unsent) {
        null -> Unit
        0 -> NothingToLose(onEvent, modifier)
        else -> ChangesToLose(state.unsent, state, onEvent, modifier)
    }
}

@Composable
private fun NothingToLose(onEvent: (LogOutEvent) -> Unit, modifier: Modifier = Modifier) {
    QuestionCard(
        title = stringResource(Res.string.log_out_title),
        modifier = modifier,
        buttons = {
            // The second button moves below the first where the two don't fit, as with a large font.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small, Alignment.End)) {
                QuestionButton(stringResource(Res.string.cancel), { onEvent(LogOutEvent.CancelClicked) })
                QuestionButton(stringResource(Res.string.log_out), { onEvent(LogOutEvent.LogOutClicked) })
            }
        },
    ) { Text(stringResource(Res.string.log_out_line)) }
}

@Composable
private fun ChangesToLose(
    unsent: Int,
    state: LogOutState,
    onEvent: (LogOutEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    QuestionCard(
        title = pluralStringResource(Res.plurals.unsent_title, unsent, unsent),
        modifier = modifier,
        // Three don't fit side by side on a phone.
        buttons = {
            Column(horizontalAlignment = Alignment.End) {
                if (state.lapsed) {
                    QuestionButton(stringResource(SharedRes.string.log_in), { onEvent(LogOutEvent.LogInClicked) })
                } else {
                    QuestionButton(
                        label = stringResource(if (state.sending) Res.string.syncing else Res.string.sync_and_log_out),
                        onClick = { onEvent(LogOutEvent.SyncAndLogOutClicked) },
                        enabled = !state.sending,
                    )
                }
                QuestionButton(stringResource(Res.string.log_out_anyway), { onEvent(LogOutEvent.LogOutClicked) })
                QuestionButton(stringResource(Res.string.cancel), { onEvent(LogOutEvent.CancelClicked) })
            }
        },
    ) {
        Text(pluralStringResource(Res.plurals.unsent_line, unsent))
        val reason = if (state.lapsed) Res.string.unsent_logged_out else state.failure?.message
        if (reason != null) {
            Text(
                text = stringResource(reason),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

private val LoadFailure.message: StringResource
    get() = when (this) {
        LoadFailure.Offline -> SharedRes.string.load_failure_offline
        LoadFailure.NotAnswering -> SharedRes.string.load_failure_not_answering
        LoadFailure.Other -> Res.string.sync_failed
    }

@FormFactorPreviews
@Composable
internal fun LogOutPreview() = LogOutPreview(LogOutState(unsent = 0))

@FormFactorPreviews
@Composable
internal fun LogOutUnsentPreview() = LogOutPreview(LogOutState(unsent = 3))

@FormFactorPreviews
@Composable
internal fun LogOutSendingPreview() = LogOutPreview(LogOutState(unsent = 3, sending = true))

@FormFactorPreviews
@Composable
internal fun LogOutOfflinePreview() = LogOutPreview(LogOutState(unsent = 3, failure = LoadFailure.Offline))

@FormFactorPreviews
@Composable
internal fun LogOutLapsedPreview() = LogOutPreview(LogOutState(unsent = 1, lapsed = true))

@Composable
private fun LogOutPreview(state: LogOutState) = QuestionPreview { LogOutScreen(state, onEvent = {}) }
