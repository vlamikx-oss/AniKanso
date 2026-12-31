// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.common.failureOrNull
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import dev.vlamikx.anikanso.feature.media.domain.MediaRepository
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.domain.MediaTracking
import dev.vlamikx.anikanso.feature.profile.api.Heart
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** Media details of the title [mediaId]. One of these is one visit. */
@AssistedInject
internal class MediaViewModel(
    @Assisted private val mediaId: Int,
    private val repository: MediaRepository,
    private val settings: DeviceSettings,
    private val viewer: ViewerMedia,
    private val clock: Clock,
    private val timeZone: TimeZoneProvider,
) : ContractViewModel<MediaState, MediaEvent, MediaSideEffect>(MediaState.Opening) {

    private var pageJob: Job? = null

    /** Whether a request for the page is running. Another one would only ask the same again. */
    private var fetching = false

    /** Why the last request for the page failed, if it did. */
    private var failure: Throwable? = null

    /** The same for the people and the other titles. They wait until someone is near them or refreshes. */
    private var lowerJob: Job? = null
    private var fetchingLower = false
    private var lowerFailure: Throwable? = null
    private var lower = LowerContent()

    private val themeSongs = ThemeSongsLoader(
        scope = viewModelScope,
        isShown = isShown,
        logger = logger,
        songs = { refresh -> repository.themeSongs(mediaId, refresh) },
        show = { songs ->
            lower = lower.copy(themeSongs = songs.toImmutableList())
            updatePage { copy(lower = this@MediaViewModel.lower) }
        },
    )

    /** Whether it is an anime or a manga, once the page has told. The heart depends on it. */
    private val shownType = MutableStateFlow<MediaType?>(null)
    private var favourite: Heart? = null

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private val hearts = shownType.filterNotNull().flatMapLatest { viewer.heart(it, mediaId) }

    init {
        load(refresh = false)
        viewModelScope.launch {
            hearts.collect {
                favourite = it
                updatePage { copy(favourite = it) }
            }
        }
    }

    override fun processEvent(event: MediaEvent) {
        when (event) {
            MediaEvent.Refresh -> refresh()

            // What failed isn't stored, so it is fetched without asking for a refresh.
            MediaEvent.Retry -> if (!fetching) load(refresh = false)

            is MediaEvent.Lower -> onLower(event)

            MediaEvent.MinutePassed -> updatePage { copy(now = clock.now(), timeZone = timeZone()) }

            MediaEvent.BlurredClicked -> updatePage { copy(revealed = true) }

            is MediaEvent.Unfold -> updatePage { copy(unfolded = unfolded.after(event)) }

            is MediaEvent.Track -> track(event)

            is MediaEvent.Open -> withPage { opened(event) }

            MediaEvent.OpenOnAniListClicked -> withPage { MediaSideEffect.OpenPage(media.aniListUrl()) }

            MediaEvent.ShareClicked -> withPage { MediaSideEffect.ShareLink(media.aniListUrl()) }

            is MediaEvent.Leave -> emitSideEffect(event.sideEffect())
        }
    }

    private fun track(event: MediaEvent.Track) {
        val page = currentState as? MediaState.Page ?: return
        val title = page.media.title.shownIn(page.titleLanguage)
        when (event) {
            MediaEvent.HeartClicked ->
                viewer.tapHeart(page.media.type, mediaId) { emitSideEffect(MediaSideEffect.LogInToSave) }

            is MediaEvent.AddClicked -> viewer.library.add(page.media, title, event.status)

            MediaEvent.PlusOneClicked -> viewModelScope.launch {
                val result = viewer.library.plusOne(mediaId)
                if (result is IncrementResult.Completed) {
                    emitSideEffect(MediaSideEffect.Completed(mediaId, title, result.scored))
                }
            }
        }
    }

    private fun onLower(event: MediaEvent.Lower) {
        val isNeeded = when (event) {
            MediaEvent.LowerSectionsNear -> lowerJob == null
            MediaEvent.LowerSectionsRetry -> !fetchingLower
        }
        if (!isNeeded) return
        loadLower(refresh = false)
        themeSongs.load(refresh = false)
    }

    private fun refresh() {
        when (currentState) {
            is MediaState.Page -> {
                updatePage { copy(refreshing = true) }
                if (!fetching) load(refresh = true)
                if (!fetchingLower) loadLower(refresh = true)
                themeSongs.load(refresh = true)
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
            combine(repository.page(mediaId, refresh), viewer.library.tracking(mediaId), ::Pair)
                .collect { (page, tracking) -> show(page, tracking) }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun loadLower(refresh: Boolean) {
        fetchingLower = refresh
        // Another language of the voice actors is no reason to refresh once more.
        var force = refresh
        lowerJob?.cancel()
        lowerJob = viewModelScope.launch {
            // A page that another one covers would only spend AniList's requests on it. It catches up when it is back.
            combine(settings.voiceActorLanguage, isShown) { language, isShown -> language.takeIf { isShown } }
                .filterNotNull()
                .distinctUntilChanged()
                .flatMapLatest { repository.sections(mediaId, it, force.also { force = false }) }
                .collect(::showLower)
        }
    }

    private fun showLower(sections: Cached<MediaSections>) {
        fetchingLower = sections.isFetching
        lowerFailure = sections.failureOrNull()
        val known = (sections as? Cached.Content)?.value
        lower = lower.copy(
            sections = known,
            failure = lowerFailure?.takeUnless { known.isComplete }?.let(LoadFailure::of),
        )
        updatePage { copy(lower = this@MediaViewModel.lower) }
        endRefresh()
    }

    private fun show(page: Cached<MediaPage>, tracking: MediaTracking?) {
        fetching = page.isFetching
        failure = page.failureOrNull()
        val before = currentState as? MediaState.Page
        if ((page as? Cached.Content)?.value == MediaPage.Hidden) {
            // It shows none of the lower sections, so nothing keeps them fresh. The page asks anew if it shows again.
            lowerJob?.cancel()
            lowerJob = null
            fetchingLower = false
            lowerFailure = null
            themeSongs.stop()
            lower = LowerContent()
        }
        updateState { page.toState(tracking, before) }
        (currentState as? MediaState.Page)?.let { shownType.value = it.media.type }
        endRefresh()
    }

    /** Ends the refresh someone asked for once both requests are over, and says so if one failed. */
    private fun endRefresh() {
        val page = (currentState as? MediaState.Page)?.takeIf { it.refreshing } ?: return
        if (fetching || fetchingLower) return
        updatePage { copy(refreshing = false) }

        // What has no place on the page without it, the page itself says.
        val reason = failure.takeIf { page.top is TopContent.Loaded }
            ?: lowerFailure.takeIf { page.lower.sections.isComplete }
            ?: return
        logger.w(reason) { "Refreshing the page failed." }
        emitSideEffect(
            if (reason is AppError.NotFound) {
                MediaSideEffect.GoneFromAniList
            } else {
                MediaSideEffect.RefreshFailed(LoadFailure.of(reason))
            },
        )
    }

    /** What the screen shows for this, when [before] was the page it showed last, if it was one. */
    private fun Cached<MediaPage>.toState(tracking: MediaTracking?, before: MediaState.Page?): MediaState =
        when (this) {
            Cached.Loading -> MediaState.Loading

            is Cached.Failed ->
                if (failure is AppError.NotFound) MediaState.NotFound else MediaState.Failed(LoadFailure.of(failure))

            is Cached.Content -> when (val page = value) {
                MediaPage.Hidden -> MediaState.Hidden(isGuest = tracking == null)

                is MediaPage.Shown -> MediaState.Page(
                    media = page.media,
                    titleLanguage = page.titleLanguage,
                    top = page.topContent(failure),
                    now = clock.now(),
                    refreshing = before?.refreshing == true,
                    revealed = before?.revealed == true,
                    timeZone = timeZone(),
                    unfolded = before?.unfoldedFor(page) ?: Unfolded(),
                    lower = lower,
                    canEdit = tracking != null,
                    entry = if (tracking == null) EntryContent.Guest else tracking.contentOf(page),
                    favourite = favourite,
                )
            }
        }

    /** Does what [sideEffect] makes of the page, if there is one and it makes something of it. */
    private fun withPage(sideEffect: MediaState.Page.() -> MediaSideEffect?) {
        (currentState as? MediaState.Page)?.sideEffect()?.let { emitSideEffect(it) }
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

internal val Cached<*>.isFetching: Boolean
    get() = this is Cached.Loading || (this is Cached.Content && refreshing)

/** Null while nobody knows: adding it could replace the entry that AniList has. */
private fun MediaTracking.contentOf(page: MediaPage.Shown): EntryContent? {
    val entry = entry ?: return EntryContent.NotInLibrary.takeIf { isFetched }
    return EntryContent.InLibrary(
        LibraryItem(
            media = page.media,
            status = entry.status,
            progress = entry.progress,
            scoreRaw = entry.scoreRaw,
            scoreFormat = entry.scoreFormat,
            titleLanguage = page.titleLanguage,
            airedEpisodes = entry.airedEpisodes,
        ),
    )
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

private fun MediaEvent.Leave.sideEffect(): MediaSideEffect = when (this) {
    MediaEvent.BackClicked -> MediaSideEffect.GoBack
    MediaEvent.LogInClicked -> MediaSideEffect.OpenLogin
    MediaEvent.SettingsClicked -> MediaSideEffect.OpenSettings
}

internal fun Unfolded.after(event: MediaEvent.Unfold): Unfolded = when (event) {
    MediaEvent.SynopsisToggled -> copy(synopsis = !synopsis)
    is MediaEvent.SpoilerClicked -> copy(spoilers = (spoilers + event.index).toImmutableSet())
    MediaEvent.InfoToggled -> copy(info = !info)
    MediaEvent.AllTagsToggled -> copy(allTags = !allTags)
    MediaEvent.SpoilerTagsToggled -> copy(spoilerTags = !spoilerTags)
    MediaEvent.AllThemeSongsToggled -> copy(allThemeSongs = !allThemeSongs)
    MediaEvent.SpoilerThemeSongsToggled -> copy(spoilerThemeSongs = !spoilerThemeSongs)
    is MediaEvent.PictureClicked -> copy(picture = event.picture)
    MediaEvent.PictureClosed -> copy(picture = null)
}

private fun MediaState.Page.opened(event: MediaEvent.Open): MediaSideEffect? = when (event) {
    is MediaEvent.GenreClicked -> MediaSideEffect.OpenGenre(media.type, event.genre)
    is MediaEvent.TagClicked -> MediaSideEffect.OpenTag(media.type, event.tag)
    MediaEvent.SeasonClicked -> loadedTop?.season?.let { MediaSideEffect.OpenSeason(it) }
    is MediaEvent.LinkClicked -> MediaSideEffect.OpenPage(event.url)
    is MediaEvent.TitleClicked -> MediaSideEffect.OpenMedia(event.mediaId)
    is MediaEvent.PersonClicked -> MediaSideEffect.OpenPerson(event.kind, event.id)
    is MediaEvent.EditEntryClicked -> MediaSideEffect.OpenEditEntry(event.mediaId)
    is MediaEvent.SeeAllClicked -> MediaSideEffect.OpenList(media.id, event.kind)
}

private val MediaState.Page.loadedTop: MediaTop? get() = (top as? TopContent.Loaded)?.top

/** What stays open when [page] comes after this one. The spoilers of another synopsis have other numbers. */
private fun MediaState.Page.unfoldedFor(page: MediaPage.Shown): Unfolded =
    if (page.top?.description == loadedTop?.description) unfolded else unfolded.copy(spoilers = persistentSetOf())

/** The page of this title on AniList's own site. */
private fun MediaCard.aniListUrl(): String = when (type) {
    MediaType.ANIME -> "https://anilist.co/anime/$id"
    MediaType.MANGA -> "https://anilist.co/manga/$id"
}
