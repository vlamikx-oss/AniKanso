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
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.offerRetry
import dev.vlamikx.anikanso.feature.discover.domain.SeasonSort
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.coroutines.launch

/**
 * Connects the seasonal chart, which opens on [season], to its ViewModel, and reloads the titles, goes back or says what
 * failed for it.
 */
@Composable
internal fun SeasonalRoute(
    season: Season,
    onBack: () -> Unit,
    onOpenMedia: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Kept for when Android ends the app in the background and starts it again.
    var shown by rememberSaveable(stateSaver = SeasonalChartSaver) { mutableStateOf(SeasonalChart(season)) }
    val viewModel = assistedMetroViewModel<SeasonalViewModel, SeasonalViewModel.Factory> { create(shown) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    SideEffect { shown = state.chart }

    val titles = viewModel.titles.collectAsLazyPagingItems()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // "Retry" is for the chart that failed.
    SideEffect(state.chart) { snackbars.currentSnackbarData?.dismiss() }

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is SeasonalSideEffect.OpenMedia -> onOpenMedia(sideEffect.mediaId)

            SeasonalSideEffect.ReloadTitles -> titles.refresh()

            // Launched, so that a snackbar that is showing doesn't hold back the side effects after it.
            is SeasonalSideEffect.RefreshFailed -> scope.launch {
                if (snackbars.offerRetry(sideEffect.failure)) viewModel.onEvent(SeasonalEvent.Refresh)
            }

            SeasonalSideEffect.GoBack -> onBack()
        }
    }

    SeasonalScreen(
        titles = titles,
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbars) },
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
