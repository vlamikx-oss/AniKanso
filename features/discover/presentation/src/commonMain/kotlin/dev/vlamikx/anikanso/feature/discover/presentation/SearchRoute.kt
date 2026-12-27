// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.refreshFailedMessage
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

/** Where the results of a search lead. */
internal class SearchLinks(val media: MediaLinks, val openPerson: (kind: PersonKind, id: Int) -> Unit)

/**
 * Connects the search, which opens on [start], to its ViewModel, and reloads, goes back or says what failed for it. With
 * [focusField] someone can type at once.
 */
@Composable
internal fun SearchRoute(
    messages: AppMessages,
    start: SearchStart,
    focusField: Boolean,
    onBack: () -> Unit,
    links: SearchLinks,
    modifier: Modifier = Modifier,
) {
    // Kept like the text of the field, for when Android ends the app in the background and starts it again.
    var shown by rememberSaveable(stateSaver = SearchStart.Saver) { mutableStateOf(start) }
    val viewModel = assistedMetroViewModel<SearchViewModel, SearchViewModel.Factory> { create(shown) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    SideEffect { shown = SearchStart(state.type, state.query, state.filters, state.sort) }

    val results = viewModel.results.collectAsLazyPagingItems()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is OpenEditEntry -> links.media.edit(sideEffect.mediaId)

            is SearchSideEffect.OpenMedia -> links.media.open(sideEffect.mediaId)

            is SearchSideEffect.OpenPerson -> links.openPerson(sideEffect.kind, sideEffect.id)

            SearchSideEffect.ReloadResults -> results.refresh()

            is SearchSideEffect.RefreshFailed ->
                messages.post(
                    refreshFailedMessage(sideEffect.failure, viewModel) {
                        viewModel.onEvent(SearchEvent.Refresh)
                    },
                )

            SearchSideEffect.GoBack -> onBack()
        }
    }

    SearchScreen(
        results = results,
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        focusField = focusField,
    )
}
