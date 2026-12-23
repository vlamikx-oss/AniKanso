// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.ReportDrawnWhen
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Connects Home to its ViewModel, opens what its side effects ask for, and reports when Home is drawn (ADR-0077). */
@Composable
internal fun HomeRoute(
    onLogIn: () -> Unit,
    onBrowseDiscover: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            HomeSideEffect.OpenLogin -> onLogIn()
            HomeSideEffect.OpenDiscover -> onBrowseDiscover()
        }
    }
    // Neither State waits for the database. One that does, such as placeholders, mustn't count as drawn.
    ReportDrawnWhen { true }

    HomeScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
