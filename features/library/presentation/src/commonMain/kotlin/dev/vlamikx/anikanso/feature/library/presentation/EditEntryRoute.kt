// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

/** Connects the sheet of the media [mediaId] to its ViewModel, and closes it or opens a screen when that asks for it. */
@Composable
internal fun EditEntryRoute(
    mediaId: Int,
    onClose: () -> Unit,
    onLogIn: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditEntryViewModel =
        assistedMetroViewModel<EditEntryViewModel, EditEntryViewModel.Factory> { create(mediaId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            EditEntrySideEffect.Close -> onClose()
            EditEntrySideEffect.OpenLogin -> onLogIn()
            EditEntrySideEffect.OpenSettings -> onOpenSettings()
        }
    }

    EditEntryScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
