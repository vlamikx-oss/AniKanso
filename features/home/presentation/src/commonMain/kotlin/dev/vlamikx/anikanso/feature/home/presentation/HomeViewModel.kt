// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.Sync
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStatus
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.isInProgress
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.model.viewerIdOrNull
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.home.domain.HomeEntry
import dev.vlamikx.anikanso.feature.home.domain.HomeSection
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** Home. It follows the [session], and shows what to go on with while there is a Viewer. */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class HomeViewModel(
    private val session: Session,
    private val held: HeldSections,
    private val deviceSettings: DeviceSettings,
    private val edits: HomeEdits,
    private val sync: Sync,
    private val clock: Clock,
) : ContractViewModel<HomeState, HomeEvent, HomeSideEffect>(initialState(session.state.value, clock.now())) {

    /** The time that the page shows. */
    private val now = MutableStateFlow(clock.now())

    /** Whether Home went off screen since its rows were last read. */
    private var left = false

    /** The Sync someone asked for here. */
    private var syncJob: Job? = null

    init {
        viewModelScope.launch {
            // A Session that lapses, or is renewed, goes on with the same Library and the same rows.
            session.state.onEach { updateState { after(it, clock.now()) } }
                .map { it.viewerIdOrNull }
                .distinctUntilChanged()
                .collectLatest { viewerId -> if (viewerId != null) followLibrary() }
        }
    }

    override fun processEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.LogInClicked -> emitSideEffect(HomeSideEffect.OpenLogin)

            HomeEvent.BrowseDiscoverClicked -> emitSideEffect(HomeSideEffect.OpenDiscover)

            is HomeEvent.TitleClicked -> emitSideEffect(HomeSideEffect.OpenMedia(event.mediaId))

            is HomeEvent.EditClicked -> emitSideEffect(HomeSideEffect.OpenEditEntry(event.mediaId))

            is HomeEvent.PlusOneClicked -> plusOne(event.mediaId)

            is HomeEvent.SectionToggled -> toggle(event.section)

            HomeEvent.Refresh -> {
                updatePage { copy(refreshing = true) }
                syncNow()
            }

            HomeEvent.Retry -> syncNow()

            HomeEvent.Shown -> {
                // The rows of the first visit are being read already.
                if (left) held.hold()
                left = false
            }

            HomeEvent.Left -> {
                left = true
                held.letGo()
            }

            HomeEvent.MinutePassed -> now.value = clock.now()
        }
    }

    private fun toggle(section: HomeSection) = updatePage {
        copy(unfolded = (if (section in unfolded) unfolded - section else unfolded + section).toImmutableSet())
    }

    private fun plusOne(mediaId: Int) {
        val content = (currentState as? HomeState.Viewer)?.content as? HomeContent.Loaded
        val item = content?.sections?.firstNotNullOfOrNull { shown ->
            shown.items.firstOrNull { it.media.id == mediaId }
        } ?: return
        viewModelScope.launch {
            val result = edits.plusOne(mediaId)
            if (result is IncrementResult.Completed) {
                val title = item.media.title.shownIn(item.titleLanguage)
                emitSideEffect(HomeSideEffect.Completed(mediaId, title, result.scored))
            }
        }
    }

    private suspend fun followLibrary() = coroutineScope {
        launch { edits.waiting.collect { updatePage { copy(waitingChanges = it) } } }
        combine(
            held.rows,
            sync.status,
            session.state,
            deviceSettings.listLayout,
            now,
        ) { rows, status, session, layout, now ->
            val content = rows?.toContent() ?: contentBeforeFirstSync(status, session is SessionState.Lapsed)
            updatePage { copy(now = now, read = true, layout = layout, content = content) }
        }.collect {}
    }

    private fun syncNow() {
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            // The indicator someone pulled down stays until it has seen a refresh begin and end.
            val shown = launch { delay(ShortestRefresh) }
            // Whoever runs it says why it failed.
            sync.syncNow()
            held.readAnew()
            shown.join()
            updatePage { copy(refreshing = false) }
        }
    }

    private fun SectionRows.toContent(): HomeContent = when {
        sections.isNotEmpty() -> HomeContent.Loaded(
            sections.map { (section, rows) -> ShownSection(section, rows.map(::itemOf).toImmutableList()) }
                .toImmutableList(),
        )

        library.isEmpty -> HomeContent.Empty

        else -> HomeContent.CaughtUp
    }

    private fun updatePage(reducer: HomeState.Viewer.() -> HomeState.Viewer) =
        updateState { if (this is HomeState.Viewer) reducer() else this }
}

private val ShortestRefresh = 300.milliseconds

private fun initialState(session: SessionState, now: Instant): HomeState = when (session) {
    SessionState.Guest -> HomeState.Guest
    is SessionState.LoggedIn -> HomeState.Viewer(now)
    is SessionState.Lapsed -> HomeState.Viewer(now, lapsed = true)
}

/** This page once [session] is who uses the app. A lapsing Session, or a new login after one, keeps what it shows. */
private fun HomeState.after(session: SessionState, now: Instant): HomeState =
    when (val next = initialState(session, now)) {
        is HomeState.Viewer if this is HomeState.Viewer -> copy(lapsed = next.lapsed)
        else -> next
    }

/** What there is to show until a Sync has fetched the Library once. */
private fun contentBeforeFirstSync(sync: SyncStatus, lapsed: Boolean): HomeContent = when {
    lapsed -> HomeContent.Failed(canRetry = false)
    sync.running || sync.lastOutcome == null || sync.lastOutcome == SyncOutcome.Done -> HomeContent.Loading
    else -> HomeContent.Failed(canRetry = true)
}

private fun SectionRows.itemOf(entry: HomeEntry) = LibraryItem(
    media = entry.media,
    status = entry.status,
    progress = entry.progress,
    scoreRaw = entry.scoreRaw,
    scoreFormat = library.scoreFormat,
    titleLanguage = library.titleLanguage,
    airedEpisodes = entry.airedEpisodes,
    // One that is no longer watched or read, such as a completed one, keeps its place and says so.
    showStatus = !entry.status.isInProgress,
)
