// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesRepository
import dev.vlamikx.anikanso.feature.profile.domain.ProfileRepository
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** Profile. It follows the Session, and the Viewer and their Stats in [repository] while there is one, with the first of their [favourites]. */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class ProfileViewModel(
    private val session: Session,
    private val repository: ProfileRepository,
    private val favourites: FavouritesRepository,
) : ContractViewModel<ProfileState, ProfileEvent, ProfileSideEffect>(initialState(session.state.value)) {

    private var statsJob: Job? = null

    /** Whether a request for the Stats is running. Another one would only ask the same again. */
    private var fetching = false

    /** Fetches the Favourites again, after a refresh. */
    private var favouritesJob: Job? = null

    /** Whom the Stats were last loaded for. */
    private var knownSession = session.state.value

    /** Whether Profile has been on screen, so its Stats are followed. */
    private var shown = false

    init {
        viewModelScope.launch {
            session.state.collectLatest { sessionState ->
                updateState { after(sessionState) }
                if (sessionState != knownSession) {
                    knownSession = sessionState
                    stopRequests()
                    if (shown) loadStats(refresh = false)
                }
                if (sessionState == SessionState.Guest) return@collectLatest
                coroutineScope {
                    launch {
                        favourites.firstAnime(STRIP_COVERS).collect { first ->
                            updatePage { copy(favourites = first.toImmutableList()) }
                        }
                    }
                    repository.viewer().collect { viewer -> updatePage { copy(viewer = viewer) } }
                }
            }
        }
    }

    override fun processEvent(event: ProfileEvent) {
        when (event) {
            ProfileEvent.Shown -> {
                shown = true
                loadStats(refresh = false)
            }

            // What failed isn't stored, so it is fetched without asking for a refresh.
            ProfileEvent.Retry -> loadStats(refresh = false)

            ProfileEvent.Refresh -> refresh()

            ProfileEvent.SettingsClicked -> emitSideEffect(ProfileSideEffect.OpenSettings)

            ProfileEvent.LogInClicked -> emitSideEffect(ProfileSideEffect.OpenLogin)

            ProfileEvent.FavouritesClicked -> emitSideEffect(ProfileSideEffect.OpenFavourites)

            is ProfileEvent.StatsClicked -> emitSideEffect(ProfileSideEffect.OpenStats(event.type))

            ProfileEvent.OpenOnAniListClicked ->
                (currentState as? ProfileState.Viewer)?.viewer?.siteUrl?.let {
                    emitSideEffect(ProfileSideEffect.OpenPage(it))
                }
        }
    }

    private fun refresh() {
        val page = currentState as? ProfileState.Viewer ?: return
        updatePage { copy(refreshing = true) }
        if (page.lapsed || page.viewer == null) {
            // Nothing to fetch: AniList refuses the token, or the first Sync has yet to say who the Viewer is.
            if (page.lapsed) emitSideEffect(ProfileSideEffect.LogInToRefresh)
            viewModelScope.launch {
                // The indicator someone pulled down stays until it has seen a refresh begin and end.
                delay(EmptyRefresh)
                updatePage { copy(refreshing = false) }
            }
        } else {
            loadStats(refresh = true)
            refreshFavourites()
        }
    }

    /** In the background: the indicator waits for the Stats alone, and what is stored stays when this fails. */
    private fun refreshFavourites() {
        if (favouritesJob?.isActive == true) return
        favouritesJob = viewModelScope.launch {
            favourites.refreshAll().onFailure { logger.w(it) { "Refreshing the Favourites failed." } }
        }
    }

    private fun loadStats(refresh: Boolean) {
        val page = currentState as? ProfileState.Viewer ?: return
        if (fetching) return
        // Otherwise the Stats say whether they are fetched once they were read. A refresh before then starts over.
        fetching = refresh
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            statsContent(page.lapsed, refresh).collect(::show)
        }
    }

    /** What is stored is all a lapsed Session shows: AniList gives nobody the Stats without a token. */
    private fun statsContent(lapsed: Boolean, refresh: Boolean): Flow<Cached<Stats?>> = if (lapsed) {
        repository.storedStats().map { Cached.Content(it, refreshing = false) }
    } else {
        repository.stats(refresh)
    }

    private fun show(stats: Cached<Stats?>) {
        fetching = stats is Cached.Loading || (stats is Cached.Content && stats.refreshing)
        val awaited = (currentState as? ProfileState.Viewer)?.refreshing == true
        updatePage { copy(stats = stats.toContent(), refreshing = refreshing && fetching) }
        val failure = (stats as? Cached.Content)?.failure
        if (awaited && !fetching && failure != null) {
            logger.w(failure) { "Refreshing the Stats failed." }
            emitSideEffect(ProfileSideEffect.RefreshFailed(LoadFailure.of(failure)))
        }
    }

    private fun stopRequests() {
        favouritesJob?.cancel()
        statsJob?.cancel()
        fetching = false
    }

    private fun updatePage(reducer: ProfileState.Viewer.() -> ProfileState.Viewer) =
        updateState { if (this is ProfileState.Viewer) reducer() else this }
}

/**
 * This page once [session] is who uses the app. A lapsing Session, or a new login after one, keeps what it shows: a
 * different Viewer's arrives with their row.
 */
private fun ProfileState.after(session: SessionState): ProfileState = when (val next = initialState(session)) {
    is ProfileState.Viewer if this is ProfileState.Viewer -> copy(lapsed = next.lapsed, refreshing = false)
    else -> next
}

private val EmptyRefresh = 300.milliseconds

private fun initialState(session: SessionState): ProfileState = when (session) {
    SessionState.Guest -> ProfileState.Guest
    is SessionState.LoggedIn -> ProfileState.Viewer()
    is SessionState.Lapsed -> ProfileState.Viewer(lapsed = true)
}

private fun Cached<Stats?>.toContent(): StatsContent = when (this) {
    Cached.Loading -> StatsContent.Loading

    is Cached.Failed -> StatsContent.Failed(LoadFailure.of(failure))

    is Cached.Content -> value?.run {
        StatsContent.Loaded(
            anime = Totals(anime.titles, anime.minutesWatched, anime.meanScore),
            manga = Totals(manga.titles, manga.chaptersRead, manga.meanScore),
        )
    } ?: StatsContent.Missing
}
