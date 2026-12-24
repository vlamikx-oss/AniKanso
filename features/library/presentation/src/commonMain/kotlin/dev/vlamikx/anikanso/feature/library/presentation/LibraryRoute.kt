// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.EveryMinuteOnScreen
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.offerRetry
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch

/**
 * Connects the Library to its ViewModel, and does what its side effects ask for. [picks] is how many times the Library
 * has been picked in the navigation bar or rail.
 */
@Composable
internal fun LibraryRoute(
    picks: Int,
    onLogIn: () -> Unit,
    onOpenMedia: (mediaId: Int) -> Unit,
    onBrowseDiscover: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    SideEffect(picks) { viewModel.onEvent(LibraryEvent.Shown(picks)) }
    EveryMinuteOnScreen { viewModel.onEvent(LibraryEvent.MinutePassed) }

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            // Launched, so that a snackbar that is showing doesn't hold back the side effects after it.
            is LibrarySideEffect.SyncFailed -> scope.launch {
                if (snackbars.offerRetry(sideEffect.failure)) viewModel.onEvent(LibraryEvent.Refresh)
            }

            is LibrarySideEffect.OpenMedia -> onOpenMedia(sideEffect.mediaId)

            LibrarySideEffect.OpenLogin -> onLogIn()

            LibrarySideEffect.OpenDiscover -> onBrowseDiscover()
        }
    }

    LibraryScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbars) },
    )
}
