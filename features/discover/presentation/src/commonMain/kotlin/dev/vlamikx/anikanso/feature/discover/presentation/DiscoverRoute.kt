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
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.offerRetry
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch

/** Connects Discover's landing to its ViewModel, opens Charts, Seasons and the search, and says in a snackbar when a refresh failed. */
@Composable
internal fun DiscoverRoute(
    onOpenChart: (Chart) -> Unit,
    onOpenSeason: (Season) -> Unit,
    onOpenSearch: (SearchType) -> Unit,
    onOpenMedia: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DiscoverViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is DiscoverSideEffect.OpenMedia -> onOpenMedia(sideEffect.mediaId)

            // Launched, so that a snackbar that is showing doesn't hold back the side effects after it.
            is DiscoverSideEffect.RefreshFailed -> scope.launch {
                if (snackbars.offerRetry(sideEffect.failure)) viewModel.onEvent(DiscoverEvent.Refresh)
            }

            is DiscoverSideEffect.OpenChart -> onOpenChart(sideEffect.chart)

            is DiscoverSideEffect.OpenSeason -> onOpenSeason(sideEffect.season)

            is DiscoverSideEffect.OpenSearch -> onOpenSearch(sideEffect.type)
        }
    }

    DiscoverScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbars) },
    )
}
