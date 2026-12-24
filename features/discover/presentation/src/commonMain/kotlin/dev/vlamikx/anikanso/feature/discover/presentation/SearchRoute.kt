// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.offerRetry
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.coroutines.launch

/**
 * Connects the search, which opens on [start], to its ViewModel, and reloads, goes back or says what failed for it. With
 * [focusField] someone can type at once.
 */
@Composable
internal fun SearchRoute(
    start: SearchStart,
    focusField: Boolean,
    onBack: () -> Unit,
    onOpenMedia: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Kept like the text of the field, for when Android ends the app in the background and starts it again.
    var shown by rememberSaveable(stateSaver = SearchStart.Saver) { mutableStateOf(start) }
    val viewModel = assistedMetroViewModel<SearchViewModel, SearchViewModel.Factory> { create(shown) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    SideEffect { shown = SearchStart(state.type, state.query, state.filters, state.sort) }

    val results = viewModel.results.collectAsLazyPagingItems()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is SearchSideEffect.OpenMedia -> onOpenMedia(sideEffect.mediaId)

            SearchSideEffect.ReloadResults -> results.refresh()

            // Launched, so that a snackbar that is showing doesn't hold back the side effects after it.
            is SearchSideEffect.RefreshFailed -> scope.launch {
                if (snackbars.offerRetry(sideEffect.failure)) viewModel.onEvent(SearchEvent.Refresh)
            }

            SearchSideEffect.GoBack -> onBack()
        }
    }

    SearchScreen(
        results = results,
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        focusField = focusField,
        snackbarHost = { SnackbarHost(snackbars) },
    )
}
