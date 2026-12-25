// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.Sync
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStatus
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.model.viewerIdOrNull
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.domain.LibraryPage
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** The Library. It follows the [session], and shows the [openPage] while there is a Viewer. */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class LibraryViewModel(
    private val session: Session,
    private val openPage: OpenLibraryPage,
    private val deviceSettings: DeviceSettings,
    private val edits: LibraryEdits,
    private val sync: Sync,
    private val clock: Clock,
) : ContractViewModel<LibraryState, LibraryEvent, LibrarySideEffect>(initialState(session.state.value, clock.now())) {

    /** The Sync someone asked for here. */
    private var syncJob: Job? = null

    init {
        viewModelScope.launch { openPage.restore() }
        viewModelScope.launch {
            // A Session that lapses, or is renewed, goes on with the same Library and the same rows.
            session.state.onEach { updateState { after(it, clock.now()) } }
                .map { it.viewerIdOrNull }
                .distinctUntilChanged()
                .collectLatest { viewerId ->
                    if (viewerId != null) followLibrary() else openPage.onSearchEvent(LibrarySearchEvent.Closed)
                }
        }
    }

    override fun processEvent(event: LibraryEvent) {
        when (event) {
            is LibraryEvent.TypePicked -> keep { openPage.pick(event.type) }

            is LibraryEvent.TabPicked -> pickTab(event.tab)

            is LibraryEvent.SortPicked -> keep { openPage.pick(event.key) }

            is LibrarySearchEvent -> openPage.onSearchEvent(event)

            is LibraryEvent.LayoutPicked -> keep { deviceSettings.setListLayout(event.layout) }

            is LibraryEvent.Opening -> emitSideEffect(event.sideEffect())

            is LibraryEvent.PlusOneClicked -> plusOne(event.mediaId)

            is LibraryEvent.Shown -> openPage.shown(event.picks)

            LibraryEvent.Refresh -> {
                updatePage { copy(refreshing = true) }
                syncNow()
            }

            LibraryEvent.Retry -> syncNow()

            LibraryEvent.MinutePassed -> updatePage { copy(now = clock.now()) }
        }
    }

    private fun plusOne(mediaId: Int) {
        // Its row may be gone from the tab once it is completed.
        val item = (currentState as? LibraryState.Viewer)?.content?.items?.firstOrNull { it.media.id == mediaId }
        viewModelScope.launch {
            val result = edits.plusOne(mediaId)
            if (result is IncrementResult.Completed && item != null) {
                val title = item.media.title.shownIn(item.titleLanguage)
                emitSideEffect(LibrarySideEffect.Completed(mediaId, title, result.scored))
            }
        }
    }

    private fun pickTab(tab: LibraryTab) {
        val page = currentState as? LibraryState.Viewer ?: return
        val type = page.type ?: return
        val shown = (page.content as? LibraryContent.Loaded)?.selected
        keep { openPage.pick(type, tab, shown) }
    }

    /** Does the [pick]. A type, a tab or a sort holds here even if it couldn't be stored. */
    private fun keep(pick: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            pick().onFailure { error -> logger.w(error) { "Keeping what was picked failed." } }
        }
    }

    private suspend fun followLibrary() = coroutineScope {
        launch { edits.waiting.collect { updatePage { copy(waitingChanges = it) } } }
        launch { openPage.searchStates.collect { updatePage { copy(search = it) } } }
        combine(
            openPage.pages,
            sync.status,
            session.state,
            deviceSettings.listLayout,
        ) { open, status, session, layout ->
            updatePage {
                copy(
                    type = open.type,
                    sort = open.sort,
                    layout = layout,
                    content = open.page.toContent(open.searched, status, session is SessionState.Lapsed),
                )
            }
        }.collect {}
    }

    private fun syncNow() {
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            // The indicator someone pulled down stays until it has seen a refresh begin and end.
            val shown = launch { delay(ShortestRefresh) }
            // Whoever runs it says why it failed.
            sync.syncNow()
            shown.join()
            updatePage { copy(refreshing = false) }
        }
    }

    private fun updatePage(reducer: LibraryState.Viewer.() -> LibraryState.Viewer) =
        updateState { if (this is LibraryState.Viewer) reducer() else this }
}

private val ShortestRefresh = 300.milliseconds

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

/**
 * What there is to show of this page, which is null until a Sync has fetched the Library once. With [searched], it is what
 * that finds.
 */
private fun LibraryPage?.toContent(searched: LibrarySearch?, sync: SyncStatus, lapsed: Boolean): LibraryContent {
    if (this == null) {
        return when {
            lapsed -> LibraryContent.Failed(canRetry = false)
            sync.running || sync.lastOutcome == null || sync.lastOutcome == SyncOutcome.Done -> LibraryContent.Loading
            else -> LibraryContent.Failed(canRetry = true)
        }
    }
    if (searched != null) return LibraryContent.Found(searched, items().toImmutableList())
    val open = selected ?: return LibraryContent.Empty
    return LibraryContent.Loaded(tabs.toImmutableList(), open, items().toImmutableList())
}

private fun LibraryEvent.Opening.sideEffect(): LibrarySideEffect = when (this) {
    is LibraryEvent.TitleClicked -> LibrarySideEffect.OpenMedia(mediaId)
    is LibraryEvent.EditClicked -> LibrarySideEffect.OpenEditEntry(mediaId)
    LibraryEvent.LogInClicked -> LibrarySideEffect.OpenLogin
    LibraryEvent.BrowseDiscoverClicked -> LibrarySideEffect.OpenDiscover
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
        // A status tab says it for all of its rows, except one that has left it. A search finds every status.
        showStatus = selected != LibraryTab.Status(row.status),
    )
}
