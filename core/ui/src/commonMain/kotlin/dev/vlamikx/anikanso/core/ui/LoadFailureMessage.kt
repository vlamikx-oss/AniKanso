// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.LabeledAction
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_not_answering
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_not_answering_line
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_offline
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_other
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import org.jetbrains.compose.resources.stringResource

/**
 * Tells the user why nothing could be loaded, from [failure], and lets them try again. It is a [StateMessage], centred
 * where the content would be. What is already shown stays when a later load fails, so this never replaces it.
 *
 * While the user has seen that they're offline, the network's return tries again by itself, once. [retriesWhenOnline]
 * turns that off where trying again does more than read.
 *
 * [otherTitle] says what went wrong when it is neither the network nor AniList, and [retryLabel] is the button's.
 */
@Composable
fun LoadFailureMessage(
    failure: LoadFailure,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    otherTitle: String = stringResource(Res.string.load_failure_other),
    retryLabel: String = stringResource(Res.string.retry),
    retriesWhenOnline: Boolean = true,
) {
    if (failure == LoadFailure.Offline && retriesWhenOnline) WhenOnlineAgain(onRetry)
    val retry = LabeledAction(retryLabel, onRetry)
    when (failure) {
        LoadFailure.Offline ->
            StateMessage(AppIcons.Offline, stringResource(Res.string.load_failure_offline), modifier, action = retry)

        LoadFailure.NotAnswering -> StateMessage(
            icon = AppIcons.ServerDown,
            title = stringResource(Res.string.load_failure_not_answering),
            modifier = modifier,
            line = stringResource(Res.string.load_failure_not_answering_line),
            action = retry,
        )

        LoadFailure.Other ->
            StateMessage(AppIcons.Error, otherTitle, modifier, action = retry)
    }
}

/** This failure in a line under a title of the caller's own, or null when it has no words of its own. */
@Composable
fun LoadFailure.reason(): String? = when (this) {
    LoadFailure.Offline -> stringResource(Res.string.load_failure_offline)
    LoadFailure.NotAnswering -> stringResource(Res.string.load_failure_not_answering)
    LoadFailure.Other -> null
}

@FormFactorPreviews
@Composable
internal fun OfflineMessagePreview() {
    LoadFailurePreview(LoadFailure.Offline)
}

@FormFactorPreviews
@Composable
internal fun NotAnsweringMessagePreview() {
    LoadFailurePreview(LoadFailure.NotAnswering)
}

@FormFactorPreviews
@Composable
internal fun OtherFailureMessagePreview() {
    LoadFailurePreview(LoadFailure.Other)
}

@Composable
private fun LoadFailurePreview(failure: LoadFailure) {
    AniKansoPreview {
        Surface { LoadFailureMessage(failure, onRetry = {}) }
    }
}
