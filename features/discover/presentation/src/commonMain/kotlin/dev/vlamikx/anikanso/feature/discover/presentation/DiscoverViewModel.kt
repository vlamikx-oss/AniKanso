// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import dev.vlamikx.anikanso.feature.discover.domain.ChartTitles
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Discover's landing. A row asks [repository] for its Chart when it comes on screen, and follows it from then on. */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class DiscoverViewModel(private val repository: DiscoverRepository) :
    ContractViewModel<DiscoverState, DiscoverEvent, DiscoverSideEffect>(DiscoverState()) {

    private var onScreen = emptySet<Chart>()

    private val loads = mutableMapOf<Chart, Job>()

    /** The rows a request is running for. Another one would only ask the same again. */
    private val fetching = mutableSetOf<Chart>()

    /** The rows that the refresh someone asked for still waits for, and why one of them failed. */
    private val awaited = mutableSetOf<Chart>()
    private var refreshFailure: Throwable? = null

    override fun processEvent(event: DiscoverEvent) {
        when (event) {
            is DiscoverEvent.RowsOnScreen -> {
                val arrived = event.charts - onScreen
                onScreen = event.charts
                arrived.forEach { load(it, refresh = false) }
            }

            // What failed isn't stored, so it is fetched either way, except a Chart that came back empty.
            is DiscoverEvent.Retry -> load(event.chart, refresh = true)

            DiscoverEvent.Refresh -> {
                awaited += onScreen
                onScreen.forEach { load(it, refresh = true) }
                updateState { copy(refreshing = awaited.isNotEmpty()) }
            }
        }
    }

    private fun load(chart: Chart, refresh: Boolean) {
        if (chart in fetching) return
        // Otherwise the row says whether it fetches once it has read Room. A refresh before then starts it over.
        if (refresh) fetching += chart
        loads[chart]?.cancel()
        loads[chart] = viewModelScope.launch {
            repository.row(chart, refresh).collect { row -> show(chart, row) }
        }
    }

    private fun show(chart: Chart, row: Cached<ChartTitles>) {
        updateState {
            copy(
                rows = rows.map {
                    if (it.chart ==
                        chart
                    ) {
                        it.copy(content = row.toContent())
                    } else {
                        it
                    }
                }.toImmutableList(),
            )
        }
        val running = row is Cached.Loading || (row is Cached.Content && row.refreshing)
        if (running) {
            fetching += chart
        } else {
            fetching -= chart
            if (awaited.remove(chart)) {
                finishRefresh(
                    (row as? Cached.Content)?.takeIf {
                        it.value.media.isNotEmpty()
                    }?.failure,
                )
            }
        }
    }

    /** One of the awaited rows is done. The last one ends the refresh, which says once that it failed. */
    private fun finishRefresh(failure: Throwable?) {
        refreshFailure = refreshFailure ?: failure
        if (awaited.isNotEmpty()) return
        updateState { copy(refreshing = false) }
        refreshFailure?.let {
            logger.w(it) { "Refreshing the rows failed." }
            emitSideEffect(DiscoverSideEffect.RefreshFailed(LoadFailure.of(it)))
        }
        refreshFailure = null
    }
}

private fun Cached<ChartTitles>.toContent(): RowContent = when (this) {
    Cached.Loading -> RowContent.Loading

    is Cached.Failed -> RowContent.Failed(LoadFailure.of(failure))

    // No Chart is ever empty, so AniList's answer was broken, and it says nothing worth keeping.
    is Cached.Content if value.media.isEmpty() -> when {
        refreshing -> RowContent.Loading
        else -> RowContent.Failed(failure?.let(LoadFailure::of) ?: LoadFailure.Other)
    }

    is Cached.Content -> RowContent.Loaded(value.media.toImmutableList(), value.titleLanguage)
}
