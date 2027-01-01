// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.Connectivity
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.viewerIdOrNull
import dev.vlamikx.anikanso.core.ui.HeartTaps
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesPage
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesRepository
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.edit_order_failed
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Favourites. It follows the Session, and the Viewer's Favourites of the open tab in [repository]. While the Viewer puts a
 * tab in order, that order is here alone. [saves] saves it, also when Favourites has closed by then.
 */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class FavouritesViewModel(
    private val session: Session,
    private val repository: FavouritesRepository,
    private val connectivity: Connectivity,
    private val saves: HeartTaps,
) : ContractViewModel<FavouritesState, FavouritesEvent, FavouritesSideEffect>(
    initialState(session.state.value, connectivity.online.value),
) {

    private var tabJob: Job? = null

    /** Fetches the tab that is to be put in order. */
    private var orderJob: Job? = null

    /** The ids of the tab that is being put in order, as they were at first. */
    private var firstOrder = emptyList<Int>()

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
                val page = currentState as? FavouritesState.Viewer
                val isSameViewer = sessionState.viewerIdOrNull == knownSession.viewerIdOrNull
                knownSession = sessionState
                stopTab()
                stopLoadingOrder()
                updateState { after(sessionState, connectivity.online.value, isSameViewer) }
                // AniList refused the token when it was asked for what is to be put in order.
                if (page?.order == EditOrder.Loading && sessionState is SessionState.Lapsed) {
                    emitSideEffect(FavouritesSideEffect.LogInToSave)
                }
                if (shown) loadTab(refresh = false)
            }
        }
        viewModelScope.launch {
            connectivity.online.collect { online -> updatePage { copy(isOnline = online) } }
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

            FavouritesEvent.EditOrderClicked -> editOrder()

            is FavouritesEvent.OrderChanged -> updatePage {
                copy(order = (order as? EditOrder.Editing)?.copy(items = event.items))
            }

            FavouritesEvent.OrderDone -> saveOrder()

            FavouritesEvent.OrderCancelled -> updatePage { copy(order = null) }

            FavouritesEvent.LogInClicked -> emitSideEffect(FavouritesSideEffect.OpenLogin)

            FavouritesEvent.BackClicked -> emitSideEffect(FavouritesSideEffect.GoBack)
        }
    }

    private fun pickTab(tab: FavouriteKind) {
        val page = currentState as? FavouritesState.Viewer ?: return
        if (page.tab == tab || page.order is EditOrder.Editing) return
        stopTab()
        stopLoadingOrder()
        updatePage { copy(tab = tab, content = null, refreshing = false) }
        loadTab(refresh = false)
    }

    private fun refresh() {
        val page = currentState as? FavouritesState.Viewer ?: return
        if (page.order is EditOrder.Editing) return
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

    /** Fetches all of the open tab, and then lets the Viewer put it in order. */
    private fun editOrder() {
        val page = currentState as? FavouritesState.Viewer ?: return
        if (page.order != null || page.content !is FavouritesContent.Loaded) return
        if (page.lapsed) return emitSideEffect(FavouritesSideEffect.LogInToSave)
        if (!page.isOnline) return
        // To save the last order after this one began would undo what the Viewer does now.
        saves.endOffer(page.tab)
        updatePage { copy(order = EditOrder.Loading) }
        orderJob = viewModelScope.launch {
            val failure = repository.fetchAll(page.tab).exceptionOrNull()
            val stored = if (failure == null) repository.stored(page.tab).first() else null
            firstOrder = stored?.items.orEmpty().map { it.id }
            updatePage { copy(order = stored?.toEditOrder()) }
            if (failure != null) {
                logger.w(failure) { "Fetching the Favourites to put in order failed." }
                emitSideEffect(
                    if (failure is AppError.TokenRefused) {
                        FavouritesSideEffect.LogInToSave
                    } else {
                        FavouritesSideEffect.EditOrderFailed(LoadFailure.of(failure))
                    },
                )
            }
        }
    }

    private fun stopLoadingOrder() {
        orderJob?.cancel()
        updatePage { copy(order = order as? EditOrder.Editing) }
    }

    /** Saves the order if it is another one. What can't be saved now stays as the Viewer put it. */
    private fun saveOrder() {
        val page = currentState as? FavouritesState.Viewer ?: return
        val items = (page.order as? EditOrder.Editing)?.items ?: return
        val ids = items.map { it.id }
        if (ids == firstOrder) return updatePage { copy(order = null) }
        if (page.lapsed) return emitSideEffect(FavouritesSideEffect.LogInToSave)
        if (!page.isOnline) return
        // The stored ones follow in a moment. The tab mustn't show the old order until then.
        updatePage {
            copy(order = null, content = (content as? FavouritesContent.Loaded)?.copy(items = items) ?: content)
        }
        saves.tap(
            target = page.tab,
            toggle = { repository.reorder(page.tab, ids).onFailure { showStored(page.tab) } },
            failed = Res.string.edit_order_failed,
            onLapsed = { emitSideEffect(FavouritesSideEffect.LogInToSave) },
        )
    }

    /**
     * Reads the [tab] again. An order that fails soon is back to the old one before anyone read the new one, so the
     * repository has nothing new to tell, and the tab would go on showing the new one.
     */
    private fun showStored(tab: FavouriteKind) {
        if ((currentState as? FavouritesState.Viewer)?.tab != tab) return
        stopTab()
        loadTab(refresh = false)
    }

    private fun stopTab() {
        tabJob?.cancel()
        fetching = false
    }

    private fun updatePage(reducer: FavouritesState.Viewer.() -> FavouritesState.Viewer) =
        updateState { if (this is FavouritesState.Viewer) reducer() else this }
}

/**
 * This page once [session] is who uses the app. A lapsing Session, or a new login after one, keeps what it shows, and the
 * order that the [same Viewer][isSameViewer] is making.
 */
private fun FavouritesState.after(session: SessionState, online: Boolean, isSameViewer: Boolean): FavouritesState =
    when (val next = initialState(session, online)) {
        is FavouritesState.Viewer if this is FavouritesState.Viewer ->
            copy(lapsed = next.lapsed, refreshing = false, order = order.takeIf { isSameViewer })

        else -> next
    }

/** Null when there is nothing to move. */
private fun FavouritesPage.toEditOrder(): EditOrder? =
    if (items.size < 2) null else EditOrder.Editing(items.toImmutableList(), titleLanguage, nameLanguage)

private val EmptyRefresh = 300.milliseconds

private fun initialState(session: SessionState, online: Boolean): FavouritesState = when (session) {
    SessionState.Guest -> FavouritesState.Guest
    is SessionState.LoggedIn -> FavouritesState.Viewer(isOnline = online)
    is SessionState.Lapsed -> FavouritesState.Viewer(lapsed = true, isOnline = online)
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
