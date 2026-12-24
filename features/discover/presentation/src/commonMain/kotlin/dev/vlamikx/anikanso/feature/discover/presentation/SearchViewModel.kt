// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.lifecycle.viewModelScope
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** The search, which opens on [type]. It searches as someone types, once they stop for a moment. */
@AssistedInject
internal class SearchViewModel(
    @Assisted type: SearchType,
    private val repository: DiscoverRepository,
    settings: DeviceSettings,
) : ContractViewModel<SearchState, SearchEvent, SearchSideEffect>(SearchState(type)) {

    /** What the field has, as a query. The state has it too once it is searched for. */
    private var typed = ""

    /** Waits for the typing to stop. */
    private var pause: Job? = null

    /**
     * What was found. A newer search ends the one before it, along with the request it may wait for, and first takes away
     * what that one found: a screen keeps the items it has until it is told of others.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val results: Flow<PagingData<SearchResult>> = state.map { it.type to it.query }
        .distinctUntilChanged()
        .flatMapLatest { (type, query) ->
            if (query.isEmpty()) {
                flowOf(NothingYet)
            } else {
                repository.search(type, query, ::onRefreshed).onStart { emit(NothingYet) }
            }
        }
        .cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            combine(settings.listLayout, repository.titleLanguage, repository.staffNameLanguage, ::SearchLook)
                .collect { look -> updateState { copy(look = look) } }
        }
    }

    override fun processEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.TextChanged -> type(event.text.toQuery())

            is SearchEvent.Submitted -> {
                typed = event.text.toQuery()
                search()
            }

            is SearchEvent.TypePicked -> search(event.type)

            // The snackbar of a refresh that failed may outlive the search it was for.
            SearchEvent.Refresh -> if (currentState.query.isNotEmpty()) {
                updateState { copy(refreshing = true) }
                emitSideEffect(SearchSideEffect.ReloadResults)
            }

            SearchEvent.BackClicked -> emitSideEffect(SearchSideEffect.GoBack)
        }
    }

    private fun type(query: String) {
        if (query == typed) return
        typed = query
        if (query.isTooShort()) {
            search()
        } else {
            pause?.cancel()
            pause = viewModelScope.launch {
                delay(TypingPause)
                search()
            }
        }
    }

    /** Searches for what is typed now. The same search again is none. */
    private fun search(type: SearchType = currentState.type) {
        pause?.cancel()
        val query = if (typed.isTooShort()) "" else typed
        if (type == currentState.type && query == currentState.query) return
        updateState { copy(type = type, query = query, refreshing = false) }
    }

    /** The first page was fetched again. Only someone who asked for that hears that it failed. */
    private fun onRefreshed(failure: Throwable?) {
        if (!currentState.refreshing) return
        updateState { copy(refreshing = false) }
        failure?.let {
            logger.w(it) { "Refreshing a search failed." }
            emitSideEffect(SearchSideEffect.RefreshFailed(LoadFailure.of(it)))
        }
    }

    /** Makes the ViewModel of a search that opens on one type. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(type: SearchType): SearchViewModel
    }
}

/** Without the spaces that make no difference, so that typing one isn't another search. */
private fun String.toQuery(): String = trim().replace(Spaces, " ")

private val Spaces = Regex("\\s+")

/** A letter alone finds nothing worth a request. */
private fun String.isTooShort(): Boolean = length < 2

private val TypingPause = 400.milliseconds

/** Loading, so that the next search doesn't start out as one that found nothing. */
private val NothingYet = PagingData.empty<SearchResult>(
    LoadStates(
        refresh = LoadState.Loading,
        prepend = LoadState.NotLoading(endOfPaginationReached = false),
        append = LoadState.NotLoading(endOfPaginationReached = false),
    ),
)
