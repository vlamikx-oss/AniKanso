// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import dev.vlamikx.anikanso.core.designsystem.component.LabeledAction
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_not_answering
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_not_answering_line
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_offline
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_cancelled
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_cancelled_line
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_checking
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_failed
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_open_again
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_title
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_try_again
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_waiting
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_waiting_line
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as CoreRes

/** What is behind AniList's page during a login, and what the Viewer comes back to. */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LoginScreen(state: LoginState, onEvent: (LoginEvent) -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.LOGIN_SCREEN),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.login_title)) },
                navigationIcon = { BackButton(onClick = { onEvent(LoginEvent.BackClicked) }) },
            )
        },
    ) { contentPadding ->
        val content = Modifier.padding(contentPadding)
        val tryAgain = LabeledAction(stringResource(Res.string.login_try_again)) { onEvent(LoginEvent.TryAgainClicked) }
        when (state) {
            LoginState.Waiting -> WaitingMessage(onOpenAgain = { onEvent(LoginEvent.OpenAgainClicked) }, content)

            LoginState.LoggingIn -> LoadingMessage(content) { SpinnerTitle(stringResource(Res.string.login_checking)) }

            LoginState.Cancelled -> StateMessage(
                icon = AppIcons.Error,
                title = stringResource(Res.string.login_cancelled),
                modifier = content,
                line = stringResource(Res.string.login_cancelled_line),
                action = tryAgain,
            )

            is LoginState.Failed -> FailedMessage(state.failure, tryAgain, content)
        }
    }
}

@Composable
private fun WaitingMessage(onOpenAgain: () -> Unit, modifier: Modifier = Modifier) {
    LoadingMessage(modifier) {
        SpinnerTitle(stringResource(Res.string.login_waiting))
        Text(
            text = stringResource(Res.string.login_waiting_line),
            modifier = Modifier.padding(top = AniKansoTheme.spacing.small),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedButton(
            onClick = onOpenAgain,
            modifier = Modifier.padding(top = AniKansoTheme.spacing.medium).pointerHoverIcon(PointerIcon.Hand),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            Icon(AppIcons.OpenInBrowser.painter(), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
            Text(
                text = stringResource(Res.string.login_open_again),
                modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
            )
        }
    }
}

@Composable
private fun SpinnerTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = AniKansoTheme.spacing.medium),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun FailedMessage(failure: LoadFailure, tryAgain: LabeledAction, modifier: Modifier = Modifier) {
    when (failure) {
        LoadFailure.Offline ->
            StateMessage(
                icon = AppIcons.Offline,
                title = stringResource(CoreRes.string.load_failure_offline),
                modifier = modifier,
                action = tryAgain,
            )

        LoadFailure.NotAnswering -> StateMessage(
            icon = AppIcons.ServerDown,
            title = stringResource(CoreRes.string.load_failure_not_answering),
            modifier = modifier,
            line = stringResource(CoreRes.string.load_failure_not_answering_line),
            action = tryAgain,
        )

        LoadFailure.Other ->
            StateMessage(AppIcons.Error, stringResource(Res.string.login_failed), modifier, action = tryAgain)
    }
}

@FormFactorPreviews
@Composable
internal fun LoginWaitingPreview() = LoginPreview(LoginState.Waiting)

@FormFactorPreviews
@Composable
internal fun LoginCheckingPreview() = LoginPreview(LoginState.LoggingIn)

@FormFactorPreviews
@Composable
internal fun LoginCancelledPreview() = LoginPreview(LoginState.Cancelled)

@FormFactorPreviews
@Composable
internal fun LoginOfflinePreview() = LoginPreview(LoginState.Failed(LoadFailure.Offline))

@FormFactorPreviews
@Composable
internal fun LoginNotAnsweringPreview() = LoginPreview(LoginState.Failed(LoadFailure.NotAnswering))

@FormFactorPreviews
@Composable
internal fun LoginFailedPreview() = LoginPreview(LoginState.Failed(LoadFailure.Other))

@Composable
private fun LoginPreview(state: LoginState) {
    AniKansoPreview { LoginScreen(state = state, onEvent = {}) }
}
