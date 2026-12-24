// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Connects the question whether to log out to its ViewModel. [onClose] closes it, and [onLogIn] opens the login. */
@Composable
internal fun LogOutRoute(
    onClose: () -> Unit,
    onLogIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LogOutViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            LogOutSideEffect.Close -> onClose()
            LogOutSideEffect.OpenLogin -> onLogIn()
        }
    }

    LogOutScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
