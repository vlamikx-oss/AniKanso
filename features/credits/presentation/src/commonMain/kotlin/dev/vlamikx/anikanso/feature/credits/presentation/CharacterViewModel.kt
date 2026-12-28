// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.failureOrNull
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.core.ui.paging.nothingYet
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.credits.domain.CharacterMedia
import dev.vlamikx.anikanso.feature.credits.domain.CharacterPage
import dev.vlamikx.anikanso.feature.credits.domain.CreditsRepository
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

/** The page of the character [characterId], which opens on [startTab]. One of these is one visit. */
@AssistedInject
internal class CharacterViewModel(
    @Assisted private val characterId: Int,
    @Assisted startTab: CharacterTab,
    private val repository: CreditsRepository,
    settings: DeviceSettings,
    session: Session,
) : ContractViewModel<CharacterState, CharacterEvent, CharacterSideEffect>(CharacterState(tab = startTab)) {

    /**
     * Voice actors of another language are another page, which waits until this one is on screen again: the Settings cover
     * it, and nobody would see what it asks AniList for.
     */
    private val voiceActors: Flow<VoiceActorLanguage> =
        combine(settings.voiceActorLanguage, isShown) { language, isShown -> language.takeIf { isShown } }
            .filterNotNull()
            .distinctUntilChanged()

    /** Not read from the state: whoever collects that counts as the screen. */
    private val mediaOpened = MutableStateFlow(startTab == CharacterTab.Media)

    /**
     * The titles the character is in, from when their tab is first open. Paging asks for the second page as soon as the
     * list shows, and most people only read the Info.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val media: Flow<PagingData<CharacterMedia>> = flow {
        emit(nothingYet())
        mediaOpened.first { it }
        emitAll(
            voiceActors.flatMapLatest { language ->
                repository.characterMedia(characterId, language).onStart { emit(nothingYet()) }
            },
        )
    }.cachedIn(viewModelScope)

    private var pageJob: Job? = null

    /** Whether a request for the page is running. Another one would only ask the same again. */
    private var fetching = false

    init {
        load(refresh = false)
        viewModelScope.launch {
            session.state.map { it != SessionState.Guest }.distinctUntilChanged()
                .collect { updateState { copy(canEdit = it) } }
        }
    }

    override fun processEvent(event: CharacterEvent) {
        when (event) {
            CharacterEvent.Refresh -> refresh()

            // What failed isn't stored, so it is fetched without asking for a refresh.
            CharacterEvent.Retry -> if (!fetching) load(refresh = false)

            is CharacterEvent.TabPicked -> {
                if (event.tab == CharacterTab.Media) mediaOpened.value = true
                updateState { copy(tab = event.tab) }
            }

            is CharacterEvent.Unfold -> updateState { copy(unfolded = unfolded.after(event)) }

            is CharacterEvent.LinkClicked -> emitSideEffect(CharacterSideEffect.OpenPage(event.url))

            is CharacterEvent.TitleClicked -> emitSideEffect(CharacterSideEffect.OpenMedia(event.mediaId))

            is CharacterEvent.EditEntryClicked -> emitSideEffect(CharacterSideEffect.OpenEditEntry(event.mediaId))

            CharacterEvent.OpenOnAniListClicked -> emitSideEffect(CharacterSideEffect.OpenPage(aniListUrl))

            CharacterEvent.ShareClicked -> emitSideEffect(CharacterSideEffect.ShareLink(aniListUrl))

            CharacterEvent.BackClicked -> emitSideEffect(CharacterSideEffect.GoBack)
        }
    }

    /** The page of this character on AniList's own site. */
    private val aniListUrl get() = "https://anilist.co/character/$characterId"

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
            voiceActors.flatMapLatest { repository.character(characterId, it, force.also { force = false }) }
                .collect(::show)
        }
    }

    private fun show(page: CharacterPage) {
        fetching = page.whole is Cached.Loading || (page.whole as? Cached.Content)?.refreshing == true
        val failure = page.whole.failureOrNull()
        updateState {
            copy(
                isRead = true,
                character = page.character,
                info = page.info,
                missing = failure?.takeIf { page.whole is Cached.Failed }?.let(::missing),
                nameLanguage = page.nameLanguage,
                titleLanguage = page.titleLanguage,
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
                    Missing.NotFound -> CharacterSideEffect.GoneFromAniList
                    is Missing.Failed -> CharacterSideEffect.RefreshFailed(reason.failure)
                },
            )
        }
    }

    /** Makes the ViewModel of one character's page. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(characterId: Int, startTab: CharacterTab): CharacterViewModel
    }
}

private fun missing(failure: Throwable): Missing =
    if (failure is AppError.NotFound) Missing.NotFound else Missing.Failed(LoadFailure.of(failure))

private fun Unfolded.after(event: CharacterEvent.Unfold): Unfolded = when (event) {
    CharacterEvent.SpoilerNamesClicked -> copy(spoilerNames = true)
    is CharacterEvent.SpoilerClicked -> copy(spoilers = (spoilers + event.index).toImmutableSet())
    CharacterEvent.PortraitClicked -> copy(portrait = true)
    CharacterEvent.PortraitClosed -> copy(portrait = false)
}
