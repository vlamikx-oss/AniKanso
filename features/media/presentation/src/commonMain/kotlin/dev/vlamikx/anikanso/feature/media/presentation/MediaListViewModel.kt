// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.core.ui.paging.nothingYet
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.media.domain.MediaListItem
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaRepository
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

/** The whole list [kind] of the title [mediaId]: its characters, staff, relations or Recommendations. */
@AssistedInject
internal class MediaListViewModel(
    @Assisted private val mediaId: Int,
    @Assisted private val kind: MediaListKind,
    private val repository: MediaRepository,
    settings: DeviceSettings,
    session: Session,
) : ContractViewModel<MediaListState, MediaListEvent, MediaListSideEffect>(MediaListState(kind)) {

    /**
     * The items of the list. Voice actors of another language are another list of characters, which waits until the list
     * is on screen again: the Settings cover it, and nobody would see what it asks AniList for.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val items: Flow<PagingData<MediaListItem>> =
        combine(settings.voiceActorLanguage, isShown) { language, isShown -> language.takeIf { isShown } }
            .filterNotNull()
            .distinctUntilChanged()
            // The other lists are the same in every language.
            .let { if (kind == MediaListKind.CHARACTERS) it else it.take(1) }
            .flatMapLatest { language ->
                // A refresh of the list before this one ends with it.
                updateState { copy(voiceActors = language, refreshing = false) }
                repository.list(mediaId, kind, language, ::onRefreshed).onStart { emit(nothingYet()) }
            }
            .cachedIn(viewModelScope)

    init {
        viewModelScope.launch { repository.listContext(mediaId).collect { updateState { copy(context = it) } } }
        viewModelScope.launch {
            session.state.map { it != SessionState.Guest }.distinctUntilChanged()
                .collect { updateState { copy(canEdit = it) } }
        }
    }

    override fun processEvent(event: MediaListEvent) {
        when (event) {
            MediaListEvent.Refresh -> {
                updateState { copy(refreshing = true) }
                emitSideEffect(MediaListSideEffect.ReloadItems)
            }

            is MediaListEvent.TitleClicked -> emitSideEffect(MediaListSideEffect.OpenMedia(event.mediaId))

            is MediaListEvent.CharacterClicked ->
                emitSideEffect(MediaListSideEffect.OpenCharacter(event.characterId))

            is MediaListEvent.EditEntryClicked -> emitSideEffect(MediaListSideEffect.OpenEditEntry(event.mediaId))

            MediaListEvent.VoiceActorsClicked -> emitSideEffect(MediaListSideEffect.OpenSettings)

            MediaListEvent.BackClicked -> emitSideEffect(MediaListSideEffect.GoBack)
        }
    }

    /** The first page was fetched again. Only someone who asked for that hears that it failed. */
    private fun onRefreshed(failure: Throwable?) {
        if (!currentState.refreshing) return
        updateState { copy(refreshing = false) }
        failure?.let {
            logger.w(it) { "Refreshing the list failed." }
            emitSideEffect(MediaListSideEffect.RefreshFailed(LoadFailure.of(it)))
        }
    }

    /** Makes the ViewModel of one list of one title. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(mediaId: Int, kind: MediaListKind): MediaListViewModel
    }
}
