// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.refreshFailedMessage
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

/** Connects the screen of [chart] to its ViewModel, and reloads the titles, goes back or says what failed for it. */
@Composable
internal fun ChartRoute(
    messages: AppMessages,
    chart: Chart,
    onBack: () -> Unit,
    media: MediaLinks,
    modifier: Modifier = Modifier,
    viewModel: ChartViewModel = assistedMetroViewModel<ChartViewModel, ChartViewModel.Factory> { create(chart) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val titles = viewModel.titles.collectAsLazyPagingItems()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is OpenEditEntry -> media.edit(sideEffect.mediaId)

            is ChartSideEffect.OpenMedia -> media.open(sideEffect.mediaId)

            ChartSideEffect.ReloadTitles -> titles.refresh()

            is ChartSideEffect.RefreshFailed ->
                messages.post(
                    refreshFailedMessage(sideEffect.failure, viewModel) {
                        viewModel.onEvent(ChartEvent.Refresh)
                    },
                )

            ChartSideEffect.GoBack -> onBack()
        }
    }

    ChartScreen(
        titles = titles,
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}
