// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesPage
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** Favourites. It follows the Session, and the Viewer's Favourites of the open tab in [repository]. */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class FavouritesViewModel(private val session: Session, private val repository: FavouritesRepository) :
    ContractViewModel<FavouritesState, FavouritesEvent, FavouritesSideEffect>(initialState(session.state.value)) {

    private var tabJob: Job? = null

    /** Whether a request for the tab is running. Another one would only ask the same again. */
    private var fetching = false

    /** Whose Favourites were last loaded. */
    private var knownSession = session.state.value

    /** Whether Favourites has been on screen, so its open tab is followed. */
    private var shown = false

    init {
        viewModelScope.launch {
            session.state.collect { sessionState ->
                if (sessionState == knownSession) return@collect
                knownSession = sessionState
                stopTab()
                updateState { after(sessionState) }
                if (shown) loadTab(refresh = false)
            }
        }
    }

    override fun processEvent(event: FavouritesEvent) {
        when (event) {
            FavouritesEvent.Shown -> {
                shown = true
                loadTab(refresh = false)
            }

            is FavouritesEvent.TabPicked -> pickTab(event.tab)

            // What failed isn't stored, so it is fetched without asking for a refresh.
            FavouritesEvent.Retry -> loadTab(refresh = false)

            FavouritesEvent.Refresh -> refresh()

            is FavouritesEvent.MediaClicked -> emitSideEffect(FavouritesSideEffect.OpenMedia(event.id))

            is FavouritesEvent.PersonClicked -> emitSideEffect(FavouritesSideEffect.OpenPerson(event.kind, event.id))

            FavouritesEvent.LogInClicked -> emitSideEffect(FavouritesSideEffect.OpenLogin)

            FavouritesEvent.BackClicked -> emitSideEffect(FavouritesSideEffect.GoBack)
        }
    }

    private fun pickTab(tab: FavouriteKind) {
        if ((currentState as? FavouritesState.Viewer)?.tab == tab) return
        stopTab()
        updatePage { copy(tab = tab, content = null, refreshing = false) }
        loadTab(refresh = false)
    }

    private fun refresh() {
        val page = currentState as? FavouritesState.Viewer ?: return
        updatePage { copy(refreshing = true) }
        if (page.lapsed || page.content == null || page.content == FavouritesContent.Loading) {
            // Nothing more to fetch: AniList refuses the token, or the first ones are already on their way.
            if (page.lapsed) emitSideEffect(FavouritesSideEffect.LogInToRefresh)
            viewModelScope.launch {
                // The indicator someone pulled down stays until it has seen a refresh begin and end.
                delay(EmptyRefresh)
                updatePage { copy(refreshing = false) }
            }
        } else {
            loadTab(refresh = true)
        }
    }

    private fun loadTab(refresh: Boolean) {
        val page = currentState as? FavouritesState.Viewer ?: return
        if (fetching) return
        // Otherwise the tab says whether it is fetched once it was read. A refresh before then starts over.
        fetching = refresh
        tabJob?.cancel()
        tabJob = viewModelScope.launch {
            favourites(page.tab, page.lapsed, refresh).collect(::show)
        }
    }

    /** What is stored is all a lapsed Session shows: AniList gives nobody the Favourites without a token. */
    private fun favourites(tab: FavouriteKind, lapsed: Boolean, refresh: Boolean): Flow<Cached<FavouritesPage?>> =
        if (lapsed) {
            repository.stored(tab).map { Cached.Content(it, refreshing = false) }
        } else {
            repository.favourites(tab, refresh)
        }

    private fun show(favourites: Cached<FavouritesPage?>) {
        fetching = favourites is Cached.Loading || (favourites is Cached.Content && favourites.refreshing)
        val awaited = (currentState as? FavouritesState.Viewer)?.refreshing == true
        updatePage { copy(content = favourites.toContent(), refreshing = refreshing && fetching) }
        val failure = (favourites as? Cached.Content)?.failure
        if (awaited && !fetching && failure != null) {
            logger.w(failure) { "Refreshing the Favourites failed." }
            emitSideEffect(FavouritesSideEffect.RefreshFailed(LoadFailure.of(failure)))
        }
    }

    private fun stopTab() {
        tabJob?.cancel()
        fetching = false
    }

    private fun updatePage(reducer: FavouritesState.Viewer.() -> FavouritesState.Viewer) =
        updateState { if (this is FavouritesState.Viewer) reducer() else this }
}

/** This page once [session] is who uses the app. A lapsing Session, or a new login after one, keeps what it shows. */
private fun FavouritesState.after(session: SessionState): FavouritesState = when (val next = initialState(session)) {
    is FavouritesState.Viewer if this is FavouritesState.Viewer -> copy(lapsed = next.lapsed, refreshing = false)
    else -> next
}

private val EmptyRefresh = 300.milliseconds

private fun initialState(session: SessionState): FavouritesState = when (session) {
    SessionState.Guest -> FavouritesState.Guest
    is SessionState.LoggedIn -> FavouritesState.Viewer()
    is SessionState.Lapsed -> FavouritesState.Viewer(lapsed = true)
}

private fun Cached<FavouritesPage?>.toContent(): FavouritesContent = when (this) {
    Cached.Loading -> FavouritesContent.Loading

    is Cached.Failed -> FavouritesContent.Failed(LoadFailure.of(failure))

    is Cached.Content -> value?.run {
        val end = when {
            isComplete -> ListEnd.Nothing
            refreshing -> ListEnd.LoadingMore
            failure != null -> ListEnd.LoadMoreFailed
            else -> ListEnd.Nothing
        }
        if (items.isEmpty() && isComplete) {
            FavouritesContent.Empty
        } else {
            FavouritesContent.Loaded(items.toImmutableList(), end, titleLanguage, nameLanguage)
        }
    } ?: FavouritesContent.Missing
}
