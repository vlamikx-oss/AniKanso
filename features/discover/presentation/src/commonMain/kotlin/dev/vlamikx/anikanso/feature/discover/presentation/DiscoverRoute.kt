// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.refreshFailedMessage
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Connects Discover's landing to its ViewModel, opens Charts, Seasons and the search, and says in a snackbar when a refresh failed. */
@Composable
internal fun DiscoverRoute(
    messages: AppMessages,
    onOpenChart: (Chart) -> Unit,
    onOpenSeason: (Season) -> Unit,
    onOpenSearch: (SearchType) -> Unit,
    media: MediaLinks,
    modifier: Modifier = Modifier,
    viewModel: DiscoverViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is OpenEditEntry -> media.edit(sideEffect.mediaId)

            is DiscoverSideEffect.OpenMedia -> media.open(sideEffect.mediaId)

            is DiscoverSideEffect.RefreshFailed ->
                messages.post(
                    refreshFailedMessage(sideEffect.failure, viewModel) {
                        viewModel.onEvent(DiscoverEvent.Refresh)
                    },
                )

            is DiscoverSideEffect.OpenChart -> onOpenChart(sideEffect.chart)

            is DiscoverSideEffect.OpenSeason -> onOpenSeason(sideEffect.season)

            is DiscoverSideEffect.OpenSearch -> onOpenSearch(sideEffect.type)
        }
    }

    DiscoverScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}
