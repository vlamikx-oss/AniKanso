// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** Connects Discover's landing to its ViewModel, and says in a snackbar when a refresh failed. */
@Composable
internal fun DiscoverRoute(modifier: Modifier = Modifier, viewModel: DiscoverViewModel = metroViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            // Launched, so that a snackbar that is showing doesn't hold back the side effects after it.
            is DiscoverSideEffect.RefreshFailed -> scope.launch {
                if (snackbars.offerRetry(sideEffect.failure)) viewModel.onEvent(DiscoverEvent.Refresh)
            }
        }
    }

    DiscoverScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbars) },
    )
}

/** Says that a refresh failed, in place of an older message, and gives whether the user wants to try again. */
private suspend fun SnackbarHostState.offerRetry(failure: LoadFailure): Boolean {
    currentSnackbarData?.dismiss()
    val result = showSnackbar(
        message = getString(failure.refreshMessage),
        actionLabel = getString(SharedRes.string.retry),
        duration = SnackbarDuration.Long,
    )
    return result == SnackbarResult.ActionPerformed
}
