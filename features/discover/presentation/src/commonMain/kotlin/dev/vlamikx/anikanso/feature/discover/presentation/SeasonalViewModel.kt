// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.core.ui.paging.nothingYet
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.OLDEST_SEASON_YEAR
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart
import dev.vlamikx.anikanso.feature.discover.domain.currentSeason
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** The seasonal chart, which opens on [start]. Another Season, format or sort is another list in its place. */
@AssistedInject
internal class SeasonalViewModel(
    @Assisted start: SeasonalChart,
    repository: DiscoverRepository,
    settings: DeviceSettings,
    clock: Clock,
    timeZone: TimeZoneProvider,
    private val library: DiscoverLibrary,
) : ContractViewModel<SeasonalState, SeasonalEvent, SeasonalSideEffect>(
    // What is announced for next year is there already.
    stateOf(start, newestYear = currentSeason(clock, timeZone).year + 1),
) {

    /**
     * The titles of the shown chart. Another one ends the request it may wait for, and takes its titles away at once:
     * under the name of another Season they would be wrong.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val titles: Flow<PagingData<RankedTitle>> = state
        .map { it.chart }
        .distinctUntilChanged()
        .flatMapLatest { chart -> repository.season(chart, ::onRefreshed).onStart { emit(nothingYet()) } }
        .cachedIn(viewModelScope)

    init {
        viewModelScope.launch { library.shown.collect { updateState { copy(library = it) } } }
        viewModelScope.launch {
            combine(settings.listLayout, repository.titleLanguage, ::ChartLook)
                .collect { look -> updateState { copy(look = look) } }
        }
    }

    override fun processEvent(event: SeasonalEvent) {
        when (event) {
            is MediaMenuEvent.EditEntryClicked -> emitSideEffect(OpenEditEntry(event.mediaId))

            is MediaMenuEvent.AddToPlanningClicked -> library.addToPlanning(event.mediaId, event.title)

            is SeasonalEvent.MediaClicked -> emitSideEffect(SeasonalSideEffect.OpenMedia(event.mediaId))

            SeasonalEvent.PreviousClicked -> step { previous }

            SeasonalEvent.NextClicked -> step { next }

            is SeasonalEvent.SeasonPicked -> show { copy(season = event.season) }

            is SeasonalEvent.FormatToggled -> show {
                val toggled = if (event.format in formats) formats - event.format else formats + event.format
                copy(formats = toggled.ifEmpty { formats })
            }

            is SeasonalEvent.SortPicked -> show { copy(sort = event.sort) }

            SeasonalEvent.Refresh -> {
                updateState { copy(refreshing = true) }
                emitSideEffect(SeasonalSideEffect.ReloadTitles)
            }

            SeasonalEvent.BackClicked -> emitSideEffect(SeasonalSideEffect.GoBack)
        }
    }

    private fun step(to: SeasonalState.() -> Season?) = to(currentState)?.let { season ->
        show { copy(season = season) }
    }

    /** Ends when another chart takes the place of the shown one, or the screen leaves its back stack. */
    fun whileShown(): Job {
        val shown = currentState.chart
        return viewModelScope.launch { state.first { it.chart != shown } }
    }

    /** Shows the chart after [change]. A refresh of the one before it is over, and the same one again is no change. */
    private fun show(change: SeasonalChart.() -> SeasonalChart) = updateState {
        val next = chart.change()
        copy(chart = next, refreshing = refreshing && next == chart)
    }

    /** The first page was fetched again. Only someone who asked for that hears that it failed. */
    private fun onRefreshed(failure: Throwable?) {
        if (!currentState.refreshing) return
        updateState { copy(refreshing = false) }
        failure?.let {
            logger.w(it) { "Refreshing the seasonal chart failed." }
            emitSideEffect(SeasonalSideEffect.RefreshFailed(LoadFailure.of(it)))
        }
    }

    /** Makes the ViewModel of a seasonal chart from what it opens on. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(start: SeasonalChart): SeasonalViewModel
    }
}

/** A link can name any year, and the nearest one that has Seasons to pick is shown for it. */
private fun stateOf(start: SeasonalChart, newestYear: Int): SeasonalState {
    val season = Season(start.season.season, start.season.year.coerceIn(OLDEST_SEASON_YEAR, newestYear))
    return SeasonalState(start.copy(season = season), newestYear)
}
