// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Connects the settings screen to its ViewModel, and does what its side effects ask for. */
@Composable
internal fun SettingsRoute(
    onBack: () -> Unit,
    onLogIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            SettingsSideEffect.GoBack -> onBack()
            SettingsSideEffect.OpenLogin -> onLogIn()
        }
    }

    SettingsScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
