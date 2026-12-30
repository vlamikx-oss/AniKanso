// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.profile.domain.ProfileRepository
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.vlamikx.anikanso.feature.profile.domain.inOverviewOrder
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** The Stats of one [type]. It follows the Session, and the Viewer's Stats in [repository] while there is one. */
@AssistedInject
internal class StatsViewModel(
    @Assisted private val type: MediaType,
    session: Session,
    private val repository: ProfileRepository,
) : ContractViewModel<StatsState, StatsEvent, StatsSideEffect>(initialState(type, session.state.value)) {

    private var statsJob: Job? = null

    /** Whether a request for the Stats is running. Another one would only ask the same again. */
    private var fetching = false

    /** Whom the Stats were last loaded for. */
    private var knownSession = session.state.value

    /** Whether the Stats have been on screen, so they are followed. */
    private var shown = false

    init {
        viewModelScope.launch {
            session.state.collect { sessionState ->
                if (sessionState == knownSession) return@collect
                knownSession = sessionState
                statsJob?.cancel()
                fetching = false
                updateState { after(sessionState) }
                if (shown) loadStats(refresh = false)
            }
        }
    }

    override fun processEvent(event: StatsEvent) {
        when (event) {
            StatsEvent.Shown -> {
                shown = true
                loadStats(refresh = false)
            }

            // What failed isn't stored, so it is fetched without asking for a refresh.
            StatsEvent.Retry -> loadStats(refresh = false)

            StatsEvent.Refresh -> refresh()

            is StatsEvent.TabPicked -> updatePage { copy(list = event.list) }

            is StatsEvent.SortPicked -> updatePage { copy(sort = event.sort) }

            is StatsEvent.ItemClicked -> emitSideEffect(StatsSideEffect.OpenItem(type, event.item))

            StatsEvent.LogInClicked -> emitSideEffect(StatsSideEffect.OpenLogin)

            StatsEvent.BackClicked -> emitSideEffect(StatsSideEffect.GoBack)
        }
    }

    private fun refresh() {
        val page = currentState as? StatsState.Viewer ?: return
        updatePage { copy(refreshing = true) }
        if (page.lapsed || page.overview == OverviewContent.Loading) {
            // Nothing more to fetch: AniList refuses the token, or the first Stats are already on their way.
            if (page.lapsed) emitSideEffect(StatsSideEffect.LogInToRefresh)
            viewModelScope.launch {
                // The indicator someone pulled down stays until it has seen a refresh begin and end.
                delay(EmptyRefresh)
                updatePage { copy(refreshing = false) }
            }
        } else {
            loadStats(refresh = true)
        }
    }

    private fun loadStats(refresh: Boolean) {
        val page = currentState as? StatsState.Viewer ?: return
        if (fetching) return
        // Otherwise the Stats say whether they are fetched once they were read. A refresh before then starts over.
        fetching = refresh
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            combine(statsContent(page.lapsed, refresh), repository.viewer(), ::Pair)
                .collect { (stats, viewer) -> show(stats, viewer?.scoreFormat) }
        }
    }

    /** What is stored is all a lapsed Session shows: AniList gives nobody the Stats without a token. */
    private fun statsContent(lapsed: Boolean, refresh: Boolean): Flow<Cached<Stats?>> = if (lapsed) {
        repository.storedStats().map { Cached.Content(it, refreshing = false) }
    } else {
        repository.stats(refresh)
    }

    private fun show(stats: Cached<Stats?>, scoreFormat: ScoreFormat?) {
        fetching = stats is Cached.Loading || (stats is Cached.Content && stats.refreshing)
        val awaited = (currentState as? StatsState.Viewer)?.refreshing == true
        updatePage { copy(overview = stats.toOverview(type, scoreFormat), refreshing = refreshing && fetching) }
        val failure = (stats as? Cached.Content)?.failure
        if (awaited && !fetching && failure != null) {
            logger.w(failure) { "Refreshing the Stats failed." }
            emitSideEffect(StatsSideEffect.RefreshFailed(LoadFailure.of(failure)))
        }
    }

    private fun updatePage(reducer: StatsState.Viewer.() -> StatsState.Viewer) =
        updateState { if (this is StatsState.Viewer) reducer() else this }

    /** Makes the ViewModel of the Stats of one type. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(type: MediaType): StatsViewModel
    }
}

/** This page once [session] is who uses the app. A lapsing Session, or a new login after one, keeps what it shows. */
private fun StatsState.after(session: SessionState): StatsState = when (val next = initialState(type, session)) {
    is StatsState.Viewer if this is StatsState.Viewer -> copy(lapsed = next.lapsed, refreshing = false)
    else -> next
}

private val EmptyRefresh = 300.milliseconds

private fun initialState(type: MediaType, session: SessionState): StatsState = when (session) {
    SessionState.Guest -> StatsState.Guest(type)
    is SessionState.LoggedIn -> StatsState.Viewer(type)
    is SessionState.Lapsed -> StatsState.Viewer(type, lapsed = true)
}

/** The Stats of [type] with scores in [scoreFormat], which is null while the Viewer isn't on the device. */
private fun Cached<Stats?>.toOverview(type: MediaType, scoreFormat: ScoreFormat?): OverviewContent = when (this) {
    Cached.Loading -> OverviewContent.Loading

    is Cached.Failed -> OverviewContent.Failed(LoadFailure.of(failure))

    is Cached.Content -> {
        val stats = value
        val ofType = if (type == MediaType.ANIME) stats?.anime else stats?.manga
        when {
            stats == null || ofType == null || scoreFormat == null -> OverviewContent.Missing
            ofType.titles == 0 -> OverviewContent.Empty
            else -> OverviewContent.Loaded(ofType.inOverviewOrder(), stats.scoreFormat, scoreFormat)
        }
    }
}
