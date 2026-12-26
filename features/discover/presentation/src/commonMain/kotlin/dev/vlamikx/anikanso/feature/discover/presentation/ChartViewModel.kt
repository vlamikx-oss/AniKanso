// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** All of one Chart, in the list layout that [settings] has for the app's lists. */
@AssistedInject
internal class ChartViewModel(
    @Assisted chart: Chart,
    repository: DiscoverRepository,
    settings: DeviceSettings,
    private val library: DiscoverLibrary,
) : ContractViewModel<ChartState, ChartEvent, ChartSideEffect>(ChartState(chart)) {

    /** The Chart's titles, which keep their place while the screen is recreated. */
    val titles: Flow<PagingData<RankedTitle>> = repository.chart(chart, ::onRefreshed).cachedIn(viewModelScope)

    init {
        viewModelScope.launch { library.shown.collect { updateState { copy(library = it) } } }
        viewModelScope.launch {
            combine(settings.listLayout, repository.titleLanguage, ::ChartLook)
                .collect { look -> updateState { copy(look = look) } }
        }
    }

    override fun processEvent(event: ChartEvent) {
        when (event) {
            is MediaMenuEvent.EditEntryClicked -> emitSideEffect(OpenEditEntry(event.mediaId))

            is MediaMenuEvent.AddToPlanningClicked -> library.addToPlanning(event.mediaId, event.title)

            is ChartEvent.MediaClicked -> emitSideEffect(ChartSideEffect.OpenMedia(event.mediaId))

            ChartEvent.Refresh -> {
                updateState { copy(refreshing = true) }
                emitSideEffect(ChartSideEffect.ReloadTitles)
            }

            ChartEvent.BackClicked -> emitSideEffect(ChartSideEffect.GoBack)
        }
    }

    /** The first page was fetched again. Only someone who asked for that hears that it failed. */
    private fun onRefreshed(failure: Throwable?) {
        if (!currentState.refreshing) return
        updateState { copy(refreshing = false) }
        failure?.let {
            logger.w(it) { "Refreshing the Chart failed." }
            emitSideEffect(ChartSideEffect.RefreshFailed(LoadFailure.of(it)))
        }
    }

    /** Makes the ViewModel of one Chart. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(chart: Chart): ChartViewModel
    }
}
