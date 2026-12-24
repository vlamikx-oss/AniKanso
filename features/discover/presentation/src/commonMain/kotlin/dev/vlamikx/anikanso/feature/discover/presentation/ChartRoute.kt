// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.offerRetry
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.coroutines.launch

/** Connects the screen of [chart] to its ViewModel, and reloads the titles, goes back or says what failed for it. */
@Composable
internal fun ChartRoute(
    chart: Chart,
    onBack: () -> Unit,
    onOpenMedia: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChartViewModel = assistedMetroViewModel<ChartViewModel, ChartViewModel.Factory> { create(chart) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val titles = viewModel.titles.collectAsLazyPagingItems()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is ChartSideEffect.OpenMedia -> onOpenMedia(sideEffect.mediaId)

            ChartSideEffect.ReloadTitles -> titles.refresh()

            // Launched, so that a snackbar that is showing doesn't hold back the side effects after it.
            is ChartSideEffect.RefreshFailed -> scope.launch {
                if (snackbars.offerRetry(sideEffect.failure)) viewModel.onEvent(ChartEvent.Refresh)
            }

            ChartSideEffect.GoBack -> onBack()
        }
    }

    ChartScreen(
        titles = titles,
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbars) },
    )
}
