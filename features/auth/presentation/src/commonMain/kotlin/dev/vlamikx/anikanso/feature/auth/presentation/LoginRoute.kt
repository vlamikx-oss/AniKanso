// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Connects the login to its ViewModel, opens AniList's page, and tells when it is gone. [onClose] leaves the screen. */
@Composable
internal fun LoginRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val openPage = rememberLoginPageOpener()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is LoginSideEffect.OpenPage -> if (!openPage(sideEffect.url)) viewModel.onEvent(LoginEvent.PageNotOpened)
            LoginSideEffect.Close -> onClose()
        }
    }

    var seen by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(LoginEvent.Resumed(seenBefore = seen))
        seen = true
        onPauseOrDispose { viewModel.onEvent(LoginEvent.Paused) }
    }

    LoginScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
