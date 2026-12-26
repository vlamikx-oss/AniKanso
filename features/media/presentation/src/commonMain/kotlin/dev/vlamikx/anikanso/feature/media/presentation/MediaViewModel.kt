// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import dev.vlamikx.anikanso.feature.media.domain.MediaRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** Media details of the title [mediaId]. One of these is one visit. */
@AssistedInject
internal class MediaViewModel(
    @Assisted private val mediaId: Int,
    private val repository: MediaRepository,
    private val session: Session,
    private val clock: Clock,
) : ContractViewModel<MediaState, MediaEvent, MediaSideEffect>(MediaState.Opening) {

    private var pageJob: Job? = null

    /** Whether a request for the page is running. Another one would only ask the same again. */
    private var fetching = false

    init {
        load(refresh = false)
    }

    override fun processEvent(event: MediaEvent) {
        when (event) {
            MediaEvent.Refresh -> refresh()

            // What failed isn't stored, so it is fetched without asking for a refresh.
            MediaEvent.Retry -> if (!fetching) load(refresh = false)

            MediaEvent.MinutePassed -> updatePage { copy(now = clock.now()) }

            MediaEvent.BlurredClicked -> updatePage { copy(revealed = true) }

            MediaEvent.BackClicked -> emitSideEffect(MediaSideEffect.GoBack)

            MediaEvent.OpenOnAniListClicked -> withLink { MediaSideEffect.OpenPage(it) }

            MediaEvent.ShareClicked -> withLink { MediaSideEffect.ShareLink(it) }

            MediaEvent.LogInClicked -> emitSideEffect(MediaSideEffect.OpenLogin)

            MediaEvent.SettingsClicked -> emitSideEffect(MediaSideEffect.OpenSettings)
        }
    }

    private fun refresh() {
        when (currentState) {
            is MediaState.Page -> {
                updatePage { copy(refreshing = true) }
                if (!fetching) load(refresh = true)
            }

            is MediaState.Failed, MediaState.NotFound -> if (!fetching) load(refresh = false)

            // There is nothing to fetch, or it's being fetched.
            is MediaState.Hidden, MediaState.Loading, MediaState.Opening -> Unit
        }
    }

    private fun load(refresh: Boolean) {
        // Otherwise the page says whether it is fetched once it was read.
        fetching = refresh
        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            val isGuest = session.state.map { it == SessionState.Guest }.distinctUntilChanged()
            combine(repository.page(mediaId, refresh), isGuest, ::Pair).collect { (page, guest) -> show(page, guest) }
        }
    }

    private fun show(page: Cached<MediaPage>, isGuest: Boolean) {
        fetching = page is Cached.Loading || (page is Cached.Content && page.refreshing)
        val before = currentState as? MediaState.Page
        updateState { page.toState(isGuest, before) }

        val failure = (page as? Cached.Content)?.failure ?: return
        // Without the top, the page itself says why it isn't there.
        val shown = (currentState as? MediaState.Page)?.top is TopContent.Loaded
        if (before?.refreshing == true && !fetching && shown) {
            logger.w(failure) { "Refreshing the page failed." }
            emitSideEffect(
                if (failure is AppError.NotFound) {
                    MediaSideEffect.GoneFromAniList
                } else {
                    MediaSideEffect.RefreshFailed(LoadFailure.of(failure))
                },
            )
        }
    }

    /** What the screen shows for this, when [before] was the page it showed last, if it was one. */
    private fun Cached<MediaPage>.toState(isGuest: Boolean, before: MediaState.Page?): MediaState = when (this) {
        Cached.Loading -> MediaState.Loading

        is Cached.Failed ->
            if (failure is AppError.NotFound) MediaState.NotFound else MediaState.Failed(LoadFailure.of(failure))

        is Cached.Content -> when (val page = value) {
            MediaPage.Hidden -> MediaState.Hidden(isGuest)

            is MediaPage.Shown -> MediaState.Page(
                media = page.media,
                titleLanguage = page.titleLanguage,
                top = page.topContent(failure),
                now = clock.now(),
                refreshing = before?.refreshing == true && refreshing,
                revealed = before?.revealed == true,
            )
        }
    }

    private fun MediaPage.Shown.topContent(failure: Throwable?): TopContent {
        val top = top
        return when {
            top != null -> TopContent.Loaded(top)
            failure == null -> TopContent.Loading
            failure is AppError.NotFound -> TopContent.NotFound
            else -> TopContent.Failed(LoadFailure.of(failure))
        }
    }

    private fun withLink(sideEffect: (String) -> MediaSideEffect) {
        (currentState as? MediaState.Page)?.let { emitSideEffect(sideEffect(it.media.aniListUrl())) }
    }

    private fun updatePage(reducer: MediaState.Page.() -> MediaState.Page) =
        updateState { if (this is MediaState.Page) reducer() else this }

    /** Makes the ViewModel of one title's page. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(mediaId: Int): MediaViewModel
    }
}

/** The page of this title on AniList's own site. */
private fun MediaCard.aniListUrl(): String = when (type) {
    MediaType.ANIME -> "https://anilist.co/anime/$id"
    MediaType.MANGA -> "https://anilist.co/manga/$id"
}
