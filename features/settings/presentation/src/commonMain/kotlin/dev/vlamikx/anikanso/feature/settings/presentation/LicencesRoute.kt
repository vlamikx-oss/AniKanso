// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Connects the licences list to its ViewModel. */
@Composable
internal fun LicencesRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LicencesViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            LicencesSideEffect.GoBack -> onBack()
        }
    }

    LicencesScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
