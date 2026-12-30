// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.failureOrNull
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.ui.HeartTaps
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.core.ui.paging.nothingYet
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.credits.domain.CreditsRepository
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonPage
import dev.vlamikx.anikanso.feature.credits.domain.PlayedCharacter
import dev.vlamikx.anikanso.feature.profile.api.Favourites
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The page of the person [id], which opens on [startTab]. One of these is one visit. */
@AssistedInject
internal class PersonViewModel(
    @Assisted private val kind: PersonKind,
    @Assisted private val id: Int,
    @Assisted startTab: PersonTab,
    private val repository: CreditsRepository,
    settings: DeviceSettings,
    session: Session,
    private val favourites: Favourites,
    private val hearts: HeartTaps,
) : ContractViewModel<PersonState, PersonEvent, PersonSideEffect>(
    PersonState(kind, pickedTab = startTab),
) {

    /**
     * Voice actors of another language are another page, which waits until this one is on screen again: the Settings cover
     * it, and nobody would see what it asks AniList for. The pages of staff and studios have none, and are the same in
     * every language.
     */
    private val voiceActors: Flow<VoiceActorLanguage> = combine(
        if (kind == PersonKind.CHARACTER) settings.voiceActorLanguage else flowOf(VoiceActorLanguage.JAPANESE),
        isShown,
    ) { language, isShown -> language.takeIf { isShown } }
        .filterNotNull()
        .distinctUntilChanged()

    /** The lists someone has seen. Not read from the state: whoever collects that counts as the screen. */
    private val opened = MutableStateFlow(setOf(currentState.tab, startTab))

    /**
     * The titles of the person, from when their tab is first open. Paging asks for the second page as soon as the list
     * shows, and most people only read the Info.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val media: Flow<PagingData<PersonMedia>> = onceOpen(PersonTab.Media) {
        voiceActors.flatMapLatest { language ->
            repository.media(kind, id, language).onStart { emit(nothingYet()) }
        }
    }

    /** The characters that a staff member plays, in the same way. */
    val characters: Flow<PagingData<PlayedCharacter>> = onceOpen(PersonTab.Characters) { repository.characters(id) }

    private var pageJob: Job? = null

    /** Whether a request for the page is running. Another one would only ask the same again. */
    private var fetching = false

    init {
        load(refresh = false)
        viewModelScope.launch {
            session.state.map { it != SessionState.Guest }.distinctUntilChanged()
                .collect { updateState { copy(canEdit = it) } }
        }
        viewModelScope.launch {
            favourites.heart(kind.favouriteKind, id).collect { updateState { copy(favourite = it) } }
        }
    }

    override fun processEvent(event: PersonEvent) {
        when (event) {
            PersonEvent.Refresh -> refresh()

            // What failed isn't stored, so it is fetched without asking for a refresh.
            PersonEvent.Retry -> if (!fetching) load(refresh = false)

            is PersonEvent.TabPicked -> {
                opened.update { it + event.tab }
                updateState { copy(pickedTab = event.tab) }
            }

            is PersonEvent.Unfold -> updateState { copy(unfolded = unfolded.after(event)) }

            PersonEvent.HeartClicked -> toggleHeart()

            is PersonEvent.LinkClicked -> emitSideEffect(PersonSideEffect.OpenPage(event.url))

            is PersonEvent.TitleClicked -> emitSideEffect(PersonSideEffect.OpenMedia(event.mediaId))

            is PersonEvent.PersonClicked -> emitSideEffect(PersonSideEffect.OpenPerson(event.kind, event.id))

            is PersonEvent.EditEntryClicked -> emitSideEffect(PersonSideEffect.OpenEditEntry(event.mediaId))

            PersonEvent.OpenOnAniListClicked -> emitSideEffect(PersonSideEffect.OpenPage(aniListUrl))

            PersonEvent.ShareClicked -> emitSideEffect(PersonSideEffect.ShareLink(aniListUrl))

            PersonEvent.BackClicked -> emitSideEffect(PersonSideEffect.GoBack)
        }
    }

    private fun toggleHeart() {
        val favouriteKind = kind.favouriteKind
        hearts.tap(
            target = favouriteKind to id,
            toggle = { favourites.toggle(favouriteKind, id) },
            onLapsed = { emitSideEffect(PersonSideEffect.LogInToSave) },
        )
    }

    /** The page of this person on AniList's own site. */
    private val aniListUrl: String
        get() {
            val path = when (kind) {
                PersonKind.CHARACTER -> "character"
                PersonKind.STAFF -> "staff"
                PersonKind.STUDIO -> "studio"
            }
            return "https://anilist.co/$path/$id"
        }

    private fun <T : Any> onceOpen(tab: PersonTab, list: () -> Flow<PagingData<T>>): Flow<PagingData<T>> = flow {
        emit(nothingYet())
        opened.first { tab in it }
        emitAll(list())
    }.cachedIn(viewModelScope)

    private fun refresh() {
        // Without the Info the page itself says that it loads, or why it can't.
        val hasInfo = currentState.info != null
        if (hasInfo) updateState { copy(refreshing = true) }
        if (!fetching) load(refresh = hasInfo)
    }

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun load(refresh: Boolean) {
        // Otherwise the page says whether it is fetched once it was read.
        fetching = refresh
        // Another language of the voice actors is no reason to refresh once more.
        var force = refresh
        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            voiceActors.flatMapLatest { repository.person(kind, id, it, force.also { force = false }) }
                .collect(::show)
        }
    }

    private fun show(page: PersonPage) {
        fetching = page.whole is Cached.Loading || (page.whole as? Cached.Content)?.refreshing == true
        val failure = page.whole.failureOrNull()
        updateState {
            copy(
                isRead = true,
                person = page.person,
                info = page.info,
                missing = failure?.takeIf { page.whole is Cached.Failed }?.let(::missing),
                nameLanguage = page.nameLanguage,
                titleLanguage = page.titleLanguage,
                hasCharacters = page.hasCharacters,
                // The spoilers of another description have other numbers.
                unfolded = if (page.info?.description == info?.description) {
                    unfolded
                } else {
                    unfolded.copy(spoilers = persistentSetOf())
                },
            )
        }
        if (!fetching) endRefresh(failure)
    }

    /** Ends the refresh someone asked for, if they did, and says so if it failed. */
    private fun endRefresh(failure: Throwable?) {
        if (!currentState.refreshing) return
        updateState { copy(refreshing = false) }
        failure?.let {
            logger.w(it) { "Refreshing the page failed." }
            emitSideEffect(
                when (val reason = missing(it)) {
                    Missing.NotFound -> PersonSideEffect.GoneFromAniList
                    is Missing.Failed -> PersonSideEffect.RefreshFailed(reason.failure)
                },
            )
        }
    }

    /** Makes the ViewModel of one person's page. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(kind: PersonKind, id: Int, startTab: PersonTab): PersonViewModel
    }
}

private val PersonKind.favouriteKind: FavouriteKind
    get() = when (this) {
        PersonKind.CHARACTER -> FavouriteKind.CHARACTER
        PersonKind.STAFF -> FavouriteKind.STAFF
        PersonKind.STUDIO -> FavouriteKind.STUDIO
    }

private fun missing(failure: Throwable): Missing =
    if (failure is AppError.NotFound) Missing.NotFound else Missing.Failed(LoadFailure.of(failure))

private fun Unfolded.after(event: PersonEvent.Unfold): Unfolded = when (event) {
    PersonEvent.SpoilerNamesClicked -> copy(spoilerNames = true)
    is PersonEvent.SpoilerClicked -> copy(spoilers = (spoilers + event.index).toImmutableSet())
    PersonEvent.PortraitClicked -> copy(portrait = true)
    PersonEvent.PortraitClosed -> copy(portrait = false)
}
