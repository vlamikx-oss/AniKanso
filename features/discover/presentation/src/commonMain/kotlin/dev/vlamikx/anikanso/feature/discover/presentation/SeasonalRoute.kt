// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.refreshFailedMessage
import dev.vlamikx.anikanso.feature.discover.domain.SeasonSort
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

/**
 * Connects the seasonal chart, which opens on [season], to its ViewModel, and reloads the titles, goes back or says what
 * failed for it.
 */
@Composable
internal fun SeasonalRoute(
    messages: AppMessages,
    season: Season,
    onBack: () -> Unit,
    media: MediaLinks,
    modifier: Modifier = Modifier,
) {
    // Kept for when Android ends the app in the background and starts it again.
    var shown by rememberSaveable(stateSaver = SeasonalChartSaver) { mutableStateOf(SeasonalChart(season)) }
    val viewModel = assistedMetroViewModel<SeasonalViewModel, SeasonalViewModel.Factory> { create(shown) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    SideEffect { shown = state.chart }

    val titles = viewModel.titles.collectAsLazyPagingItems()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is OpenEditEntry -> media.edit(sideEffect.mediaId)

            is SeasonalSideEffect.OpenMedia -> media.open(sideEffect.mediaId)

            SeasonalSideEffect.ReloadTitles -> titles.refresh()

            is SeasonalSideEffect.RefreshFailed ->
                messages.post(
                    // "Retry" is for the chart that failed.
                    refreshFailedMessage(sideEffect.failure, viewModel.whileShown()) {
                        viewModel.onEvent(SeasonalEvent.Refresh)
                    },
                )

            SeasonalSideEffect.GoBack -> onBack()
        }
    }

    SeasonalScreen(
        titles = titles,
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

/** As the names of its parts: the season, the year, the sort, then the formats. */
internal val SeasonalChartSaver = listSaver<SeasonalChart, String>(
    save = { chart ->
        listOf(chart.season.season.name, chart.season.year.toString(), chart.sort.name) + chart.formats.map { it.name }
    },
    restore = { saved ->
        val (season, year, sort) = saved
        SeasonalChart(
            season = Season(MediaSeason.valueOf(season), year.toInt()),
            formats = saved.drop(CHART_PARTS_BEFORE_FORMATS).map(MediaFormat::valueOf).toSet(),
            sort = SeasonSort.valueOf(sort),
        )
    },
)

private const val CHART_PARTS_BEFORE_FORMATS = 3
