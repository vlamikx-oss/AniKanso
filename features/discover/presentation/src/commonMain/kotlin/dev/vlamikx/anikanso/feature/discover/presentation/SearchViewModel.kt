// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.designsystem.component.GenreAndTagOptions
import dev.vlamikx.anikanso.core.designsystem.component.TagGroup
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.core.ui.paging.nothingYet
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.GenresAndTags
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.discover.domain.mediaType
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/** The search, which opens on [start]. It searches as someone types, once they stop for a moment. */
@AssistedInject
internal class SearchViewModel(
    @Assisted start: SearchStart,
    private val repository: DiscoverRepository,
    settings: DeviceSettings,
    clock: Clock,
    timeZone: TimeZoneProvider,
    private val library: DiscoverLibrary,
) : ContractViewModel<SearchState, SearchEvent, SearchSideEffect>(
    SearchState(
        type = start.type,
        // What is announced for next year is there already.
        newestYear = clock.now().toLocalDateTime(timeZone()).year + 1,
        query = start.query,
        filters = start.filters,
        sort = start.sort,
        canFilterByLibrary = library.isSearchable,
    ),
) {

    /** What the field has, as a query. The state has it too once it is searched for. */
    private var typed = start.query

    /** Waits for the typing to stop. */
    private var pause: Job? = null

    /** Follows what the picker offers, from the first time it opens. */
    private var genresAndTags: Job? = null

    /**
     * What was found. A newer search ends the one before it, along with the request it may wait for. What that one found
     * stays until the newer one has something to show, unless adult content is turned off: then it goes at once.
     */
    val results: Flow<PagingData<SearchResult>> = resultsOf(repository).cachedIn(viewModelScope)

    init {
        viewModelScope.launch { library.shown.collect { updateState { copy(library = it) } } }
        viewModelScope.launch { library.searchable.collect { moveTo { copy(canFilterByLibrary = it) } } }
        viewModelScope.launch {
            combine(settings.listLayout, repository.titleLanguage, repository.staffNameLanguage, ::SearchLook)
                .collect { look -> updateState { copy(look = look) } }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`.
    private fun resultsOf(repository: DiscoverRepository): Flow<PagingData<SearchResult>> = flow {
        // Kept from one search to the next, which may start after the option changed and not know of these.
        var adultOnScreen = false
        val requests = state.map { it.request }.distinctUntilChanged()
        val found = combine(requests, repository.showAdult, ::Pair).transformLatest { (request, showAdult) ->
            if (request == null || (adultOnScreen && !showAdult)) {
                emit(nothingYet())
                adultOnScreen = false
            }
            if (request != null) {
                if (showAdult && request.type.mediaType != null) adultOnScreen = true
                emitAll(repository.search(request, ::onRefreshed))
            }
        }
        emitAll(found)
    }

    override fun processEvent(event: SearchEvent) {
        when (event) {
            is MediaMenuEvent.EditEntryClicked -> emitSideEffect(OpenEditEntry(event.mediaId))

            is MediaMenuEvent.AddToPlanningClicked -> library.addToPlanning(event.mediaId, event.title)

            is SearchEvent.ResultClicked -> emitSideEffect(event.opens())

            is SearchEvent.TextChanged -> type(event.text.toQuery())

            is SearchEvent.Submitted -> {
                typed = event.text.toQuery()
                search()
            }

            is SearchEvent.TypePicked -> search {
                copy(type = event.type, filters = event.type.mediaType?.let(filters::keptFor) ?: filters)
            }

            is SearchEvent.FiltersPicked -> search { copy(filters = event.filters) }

            is SearchEvent.SortPicked -> search { copy(sort = event.sort) }

            SearchEvent.GenresAndTagsNeeded -> loadGenresAndTags()

            // The snackbar of a refresh that failed may outlive the search it was for.
            SearchEvent.Refresh -> if (currentState.request != null) {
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

    /** Searches for what is typed now, after [change]. The same search again is none. */
    private fun search(change: SearchState.() -> SearchState = { this }) {
        pause?.cancel()
        val query = if (typed.isTooShort()) "" else typed
        moveTo { change().copy(query = query) }
    }

    /** Applies [next]. Nobody waits any longer for the refresh of a search that it ends. */
    private fun moveTo(next: SearchState.() -> SearchState) = updateState {
        val changed = next()
        changed.copy(refreshing = refreshing && changed.request == request)
    }

    /** Once they are there, or on the way, only the database changes them. A failure is tried again. */
    private fun loadGenresAndTags() {
        if (genresAndTags != null && currentState.genresAndTags !is GenresAndTagsState.Failed) return
        genresAndTags?.cancel()
        genresAndTags = viewModelScope.launch {
            repository.genresAndTags().collect { found -> updateState { copy(genresAndTags = found.toContent()) } }
        }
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

    /** Makes the ViewModel of a search from what it opens on. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(start: SearchStart): SearchViewModel
    }
}

private fun Cached<GenresAndTags>.toContent(): GenresAndTagsState = when (this) {
    Cached.Loading -> GenresAndTagsState.Loading
    is Cached.Failed -> GenresAndTagsState.Failed(LoadFailure.of(failure))
    is Cached.Content -> GenresAndTagsState.Loaded(value.toOptions())
}

private fun GenresAndTags.toOptions() = GenreAndTagOptions(
    genres = genres.toImmutableList(),
    // AniList puts a category and the one it belongs to in one name, such as "Theme-Sci-Fi".
    tags = tags.map { TagGroup(it.name.replaceFirst("-", " · "), it.tags.toImmutableList()) }.toImmutableList(),
)

/** Without the spaces that make no difference, so that typing one isn't another search. */
private fun String.toQuery(): String = trim().replace(Spaces, " ")

private val Spaces = Regex("\\s+")

/** A letter alone finds nothing worth a request. */
private fun String.isTooShort(): Boolean = length < 2

private val TypingPause = 400.milliseconds

private fun SearchEvent.ResultClicked.opens(): SearchSideEffect = when (this) {
    is SearchEvent.MediaClicked -> SearchSideEffect.OpenMedia(mediaId)
    is SearchEvent.CharacterClicked -> SearchSideEffect.OpenCharacter(characterId)
}
