// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Connects the Library to its ViewModel, and opens what its side effects ask for. */
@Composable
internal fun LibraryRoute(
    onLogIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            LibrarySideEffect.OpenLogin -> onLogIn()
        }
    }

    LibraryScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
