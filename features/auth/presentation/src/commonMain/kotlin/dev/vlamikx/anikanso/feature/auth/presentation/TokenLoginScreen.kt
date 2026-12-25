// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_not_answering
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_offline
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_failed
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_logging_in
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.login_try_again
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_button
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_copy_link
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_hide
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_keyring_locked
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_not_a_token
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_open
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_refused
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_show
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_step_open
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_step_paste
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_title
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.token_login_token
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * The desktop's login: AniList's page first, then the token it shows. The [token] isn't part of the State, which is
 * logged, and isn't kept once the screen is gone.
 */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TokenLoginScreen(
    state: TokenLoginState,
    onEvent: (TokenLoginEvent) -> Unit,
    modifier: Modifier = Modifier,
    token: TextFieldState = remember { TextFieldState() },
) {
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.LOGIN_SCREEN),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.token_login_title)) },
                navigationIcon = { BackButton(onClick = { onEvent(TokenLoginEvent.BackClicked) }) },
            )
        },
    ) { contentPadding ->
        CenteredPane(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
            Column(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(StepGap),
            ) {
                Step(number = 1, title = stringResource(Res.string.token_login_step_open)) {
                    PageButtons(onEvent)
                }
                Step(number = 2, title = stringResource(Res.string.token_login_step_paste)) {
                    TokenForm(state, token, onEvent)
                }
            }
        }
    }
    if (state.asksAbout != null) {
        DifferentViewerDialog(
            changes = state.asksAbout,
            onLogIn = { onEvent(TokenLoginEvent.LogInAnywayClicked) },
            onCancel = { onEvent(TokenLoginEvent.CancelClicked) },
        )
    }
}

@Composable
private fun Step(number: Int, title: String, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = colors.surfaceContainer) {
        Row(
            modifier = Modifier.padding(AniKansoTheme.spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(StepGap),
        ) {
            Surface(shape = CircleShape, color = colors.primary) {
                Box(Modifier.sizeIn(minWidth = BadgeSize, minHeight = BadgeSize), contentAlignment = Alignment.Center) {
                    Text("$number", style = MaterialTheme.typography.labelLarge)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(StepGap)) {
                Text(
                    text = title,
                    modifier = Modifier.padding(top = AniKansoTheme.spacing.extraSmall).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                content()
            }
        }
    }
}

@Composable
private fun PageButtons(onEvent: (TokenLoginEvent) -> Unit) {
    // The second button moves below the first where the two don't fit, as with a large font.
    WrappingRow(spacing = AniKansoTheme.spacing.small) {
        Button(
            onClick = { onEvent(TokenLoginEvent.OpenPageClicked) },
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            IconAndLabel(AppIcons.OpenInBrowser, stringResource(Res.string.token_login_open))
        }
        TextButton(
            onClick = { onEvent(TokenLoginEvent.CopyLinkClicked) },
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            contentPadding = ButtonDefaults.TextButtonWithIconContentPadding,
        ) {
            IconAndLabel(AppIcons.Copy, stringResource(Res.string.token_login_copy_link))
        }
    }
}

@Composable
private fun IconAndLabel(icon: AppIcons, label: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(ButtonDefaults.IconSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon.painter(), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
        Text(label)
    }
}

@Composable
private fun TokenForm(state: TokenLoginState, token: TextFieldState, onEvent: (TokenLoginEvent) -> Unit) {
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(token) {
        snapshotFlow { token.text.toString() }.drop(1).collect { currentOnEvent(TokenLoginEvent.Edited) }
    }
    val logIn = { onEvent(TokenLoginEvent.LogInClicked(token.text.toString())) }
    var shown by remember { mutableStateOf(false) }
    val problem = state.problem

    Column(verticalArrangement = Arrangement.spacedBy(StepGap)) {
        OutlinedSecureTextField(
            state = token,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLoggingIn,
            label = { Text(stringResource(Res.string.token_login_token)) },
            leadingIcon = { Icon(AppIcons.Private.painter(filled = true), contentDescription = null) },
            trailingIcon = { ShowToggle(shown, onClick = { shown = !shown }) },
            supportingText = problem?.let { { Text(stringResource(it.message)) } },
            isError = problem != null,
            textObfuscationMode = if (shown) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
            // Enter logs in.
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            onKeyboardAction = { logIn() },
        )
        Button(
            onClick = logIn,
            enabled = !state.isLoggingIn && token.text.isNotBlank(),
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
        ) {
            val label = when {
                state.isLoggingIn -> Res.string.login_logging_in
                problem == TokenLoginProblem.KeyringLocked -> Res.string.login_try_again
                else -> Res.string.token_login_button
            }
            Text(stringResource(label))
        }
    }
}

@Composable
private fun ShowToggle(shown: Boolean, onClick: () -> Unit) {
    ControlHint(stringResource(if (shown) Res.string.token_login_hide else Res.string.token_login_show)) { label ->
        IconButton(onClick = onClick, modifier = label.pointerHoverIcon(PointerIcon.Hand)) {
            val icon = if (shown) AppIcons.HideToken else AppIcons.ShowToken
            Icon(icon.painter(filled = true), contentDescription = null)
        }
    }
}

private val TokenLoginProblem.message: StringResource
    get() = when (this) {
        TokenLoginProblem.NotAToken -> Res.string.token_login_not_a_token
        TokenLoginProblem.TokenRefused -> Res.string.token_login_refused
        TokenLoginProblem.Offline -> SharedRes.string.load_failure_offline
        TokenLoginProblem.NotAnswering -> SharedRes.string.load_failure_not_answering
        TokenLoginProblem.KeyringLocked -> Res.string.token_login_keyring_locked
        TokenLoginProblem.Other -> Res.string.login_failed
    }

private val StepGap = 12.dp
private val BadgeSize = 28.dp
