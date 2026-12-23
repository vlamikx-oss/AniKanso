// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.Sync
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.common.SyncStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.domain.LibraryPage
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
import dev.vlamikx.anikanso.feature.library.domain.LibrarySelection
import dev.vlamikx.anikanso.feature.library.domain.LibrarySettings
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** The Library. It follows the [session], and shows the open tab of [repository] while there is a Viewer. */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class LibraryViewModel(
    private val session: Session,
    private val repository: LibraryRepository,
    private val settings: LibrarySettings,
    private val deviceSettings: DeviceSettings,
    private val actions: LibraryEntryActions,
    private val outbox: LibraryOutbox,
    private val sync: Sync,
    private val clock: Clock,
) : ContractViewModel<LibraryState, LibraryEvent, LibrarySideEffect>(initialState(session.state.value, clock.now())) {

    /** The type and tabs picked here, starting from the stored ones. Null until those have been read. */
    private val selection = MutableStateFlow<LibrarySelection?>(null)

    /** How often the Library has been picked in the navigation bar or rail. */
    private val picks = MutableStateFlow(0)

    /** The Sync someone asked for here. */
    private var syncJob: Job? = null

    init {
        viewModelScope.launch { selection.value = settings.selection().first() }
        viewModelScope.launch {
            // A Session that lapses, or is renewed, goes on with the same Library and the same rows.
            session.state.onEach { updateState { after(it, clock.now()) } }
                .map { it.viewerId }
                .distinctUntilChanged()
                .collectLatest { viewerId -> if (viewerId != null) followLibrary() }
        }
    }

    override fun processEvent(event: LibraryEvent) {
        when (event) {
            is LibraryEvent.TypePicked -> {
                select { copy(type = event.type) }
                viewModelScope.launch { settings.setType(event.type).logFailure() }
            }

            is LibraryEvent.TabPicked -> pickTab(event.tab)

            is LibraryEvent.TitleClicked -> emitSideEffect(LibrarySideEffect.OpenMedia(event.mediaId))

            is LibraryEvent.PlusOneClicked -> viewModelScope.launch { actions.incrementProgress(event.mediaId) }

            is LibraryEvent.Shown -> picks.value = event.picks

            LibraryEvent.Refresh -> {
                updatePage { copy(refreshing = true) }
                syncNow()
            }

            LibraryEvent.Retry -> syncNow()

            LibraryEvent.LogInClicked -> emitSideEffect(LibrarySideEffect.OpenLogin)

            LibraryEvent.BrowseDiscoverClicked -> emitSideEffect(LibrarySideEffect.OpenDiscover)

            LibraryEvent.MinutePassed -> updatePage { copy(now = clock.now()) }
        }
    }

    private fun pickTab(tab: LibraryTab) {
        val page = currentState as? LibraryState.Viewer ?: return
        val type = page.type ?: return
        // Picking the tab that is open by default is no new visit to it.
        val alreadyOpen = selection.value?.tabs?.get(type) == null &&
            (page.content as? LibraryContent.Loaded)?.selected == tab
        if (!alreadyOpen) select { copy(tabs = tabs + (type to tab)) }
        viewModelScope.launch { settings.setTab(type, tab).logFailure() }
    }

    private fun Result<Unit>.logFailure() = onFailure { error -> logger.w(error) { "Keeping what was picked failed." } }

    /** A pick made before the stored ones have been read changes those. */
    private fun select(change: LibrarySelection.() -> LibrarySelection) {
        viewModelScope.launch {
            selection.filterNotNull().first()
            selection.update { it?.change() }
        }
    }

    private suspend fun followLibrary() = coroutineScope {
        launch { waitingChanges().collect { updatePage { copy(waitingChanges = it) } } }
        combine(
            openPages(),
            sync.status,
            session.state,
            deviceSettings.listLayout,
        ) { (type, page), status, session, layout ->
            updatePage {
                copy(type = type, layout = layout, content = page.toContent(status, session is SessionState.Lapsed))
            }
        }.collect {}
    }

    /** Reads the rows anew when another tab or type is picked, when the Library itself is, and when a Sync finishes. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun openPages(): Flow<Pair<MediaType, LibraryPage?>> = combine(
        selection.filterNotNull(),
        picks,
        sync.status.map { it.lastFinishedAt }.distinctUntilChanged(),
    ) { selected, _, _ -> selected }.flatMapLatest { (type, tabs) ->
        heldPage(type, tabs[type]).map { page -> type to page }
    }

    /**
     * The page as it is now, whose rows then hold still: they follow their entries, and keep their places. So nothing
     * moves away from under a finger. While there is no tab, it waits for one.
     */
    private fun heldPage(type: MediaType, tab: LibraryTab?): Flow<LibraryPage?> = flow {
        val read = repository.page(type, tab)
            .onEach { page -> if (page?.selected == null) emit(page) }
            .first { page -> page?.selected != null } ?: return@flow
        emitAll(repository.page(type, read.selected, held = read.rows.map { it.media.id }))
    }

    /** How many changes wait, or 0 until the oldest has waited for [QuietWait]: most are sent before that. */
    @OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`.
    private fun waitingChanges(): Flow<Int> = outbox.pending.transformLatest { pending ->
        if (pending == null) {
            emit(0)
        } else {
            val left = pending.oldestEditedAt + QuietWait - clock.now()
            if (left > Duration.ZERO) {
                emit(0)
                // Never longer, even if the device's clock was set back since the edit.
                delay(minOf(left, QuietWait))
            }
            emit(pending.count)
        }
    }

    private fun syncNow() {
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            // The indicator someone pulled down stays until it has seen a refresh begin and end.
            val shown = launch { delay(ShortestRefresh) }
            val failure = sync.syncNow()?.toLoadFailure()
            shown.join()
            updatePage { copy(refreshing = false) }
            if (failure != null) {
                logger.w { "The Sync someone asked for failed: $failure" }
                emitSideEffect(LibrarySideEffect.SyncFailed(failure))
            }
        }
    }

    private fun updatePage(reducer: LibraryState.Viewer.() -> LibraryState.Viewer) =
        updateState { if (this is LibraryState.Viewer) reducer() else this }
}

private val ShortestRefresh = 300.milliseconds
private val QuietWait = 1.minutes

/** Whose Library is on the device, or null for a Guest. */
private val SessionState.viewerId: Int?
    get() = when (this) {
        SessionState.Guest -> null
        is SessionState.LoggedIn -> viewerId
        is SessionState.Lapsed -> viewerId
    }

private fun initialState(session: SessionState, now: Instant): LibraryState = when (session) {
    SessionState.Guest -> LibraryState.Guest
    is SessionState.LoggedIn -> LibraryState.Viewer(now)
    is SessionState.Lapsed -> LibraryState.Viewer(now, lapsed = true)
}

/** This page once [session] is who uses the app. A lapsing Session, or a new login after one, keeps what it shows. */
private fun LibraryState.after(session: SessionState, now: Instant): LibraryState =
    when (val next = initialState(session, now)) {
        is LibraryState.Viewer if this is LibraryState.Viewer -> copy(lapsed = next.lapsed)
        else -> next
    }

/** What there is to show of this page, which is null until a Sync has fetched the Library once. */
private fun LibraryPage?.toContent(sync: SyncStatus, lapsed: Boolean): LibraryContent {
    if (this == null) {
        return when {
            lapsed -> LibraryContent.Failed(canRetry = false)
            sync.running || sync.lastOutcome == null || sync.lastOutcome == SyncOutcome.Done -> LibraryContent.Loading
            else -> LibraryContent.Failed(canRetry = true)
        }
    }
    val open = selected ?: return LibraryContent.Empty
    return LibraryContent.Loaded(tabs.toImmutableList(), open, items().toImmutableList())
}

private fun LibraryPage.items(): List<LibraryItem> = rows.map { row ->
    LibraryItem(
        media = row.media,
        status = row.status,
        progress = row.progress,
        scoreRaw = row.scoreRaw,
        scoreFormat = scoreFormat,
        titleLanguage = titleLanguage,
        airedEpisodes = row.airedEpisodes,
        // A status tab says it for all of its rows, except one that has left it.
        showStatus = selected != LibraryTab.Status(row.status),
    )
}

/** What to tell whoever asked for the Sync. A refused token has the lapsed banner to say so. */
private fun SyncOutcome.toLoadFailure(): LoadFailure? = when (this) {
    SyncOutcome.Done, SyncOutcome.TokenRefused -> null

    is SyncOutcome.Rejected -> LoadFailure.of(cause)

    is SyncOutcome.TemporaryFailure -> when (reason) {
        Reason.Offline -> LoadFailure.Offline
        Reason.NotAnswering -> LoadFailure.NotAnswering
    }
}
