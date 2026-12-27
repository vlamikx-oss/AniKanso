// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.paging.LoadState
import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.media.domain.MediaCharacter
import dev.vlamikx.anikanso.feature.media.domain.MediaListContext
import dev.vlamikx.anikanso.feature.media.domain.MediaListItem
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class MediaListViewModelTest {

    private val session = FakeSession()
    private val settings = FakeDeviceSettings()
    private val repository = FakeMediaRepository()

    /** Collects the state while the list is on screen. */
    private var screen: Job? = null

    private val context = MediaListContext(testMedia, TitleLanguage.ENGLISH, StaffNameLanguage.ROMAJI)
    private val mia = MediaListItem.Character(
        position = 0,
        MediaCharacter(testPerson(PersonKind.CHARACTER, "Mia"), CharacterRole.MAIN, voiceActor = null),
    )

    @Test
    fun itShowsTheItemsAndWhatTheyNeed() = runViewModelTest {
        repository.lists[MediaListKind.CHARACTERS] = flowOf(PagingData.from(listOf(mia)))
        val viewModel = shown(MediaListKind.CHARACTERS)
        assertEquals(MediaListState(MediaListKind.CHARACTERS), viewModel.state.value)

        repository.listContext.emit(context)
        showPaged(viewModel.items) {
            runUntilIdle()
            assertEquals(listOf<MediaListItem>(mia), items)
        }

        val expected = MediaListState(MediaListKind.CHARACTERS, context, VoiceActorLanguage.JAPANESE)
        assertEquals(expected, viewModel.state.value)
        endScreen()
    }

    @Test
    fun anotherLanguageIsAnotherListOnceTheListIsBackOnScreen() = runViewModelTest {
        // It never comes, so what shows is what the ViewModel put in its place.
        val english = MutableSharedFlow<PagingData<MediaListItem>>()
        repository.lists[MediaListKind.CHARACTERS] = flowOf(PagingData.from(listOf(mia)))
        val viewModel = shown(MediaListKind.CHARACTERS)

        showPaged(viewModel.items) {
            runUntilIdle()
            viewModel.onEvent(MediaListEvent.Refresh)
            // The Settings cover it.
            endScreen()
            repository.lists[MediaListKind.CHARACTERS] = english
            settings.setVoiceActorLanguage(VoiceActorLanguage.ENGLISH)
            runUntilIdle()
            assertEquals(listOf<MediaListItem>(mia), items)
            assertEquals(1, repository.listLoads.size)

            show(viewModel)
            runUntilIdle()
            assertEquals(emptyList(), items)
            assertEquals(LoadState.Loading, loadStates.refresh)
        }

        val languages = listOf(VoiceActorLanguage.JAPANESE, VoiceActorLanguage.ENGLISH)
        assertEquals(languages.map { MediaListKind.CHARACTERS to it }, repository.listLoads)
        assertEquals(VoiceActorLanguage.ENGLISH, viewModel.state.value.voiceActors)
        // The refresh was of the list before.
        assertEquals(false, viewModel.state.value.refreshing)
        endScreen()
    }

    @Test
    fun theOtherListsAreTheSameInEveryLanguage() = runViewModelTest {
        repository.lists[MediaListKind.STAFF] = flowOf(PagingData.empty())
        val viewModel = shown(MediaListKind.STAFF)

        showPaged(viewModel.items) {
            runUntilIdle()
            settings.setVoiceActorLanguage(VoiceActorLanguage.ENGLISH)
            runUntilIdle()
        }

        assertEquals(1, repository.listLoads.size)
        endScreen()
    }

    @Test
    fun aRefreshReloadsTheItemsAndOnlyItsFailureIsSaid() = runViewModelTest {
        repository.lists[MediaListKind.RELATIONS] = flowOf(PagingData.empty())
        val viewModel = shown(MediaListKind.RELATIONS)

        showPaged(viewModel.items) {
            runUntilIdle()
            // Nobody asked for this one.
            repository.onListRefreshed(AppError.Network())

            viewModel.onEvent(MediaListEvent.Refresh)
            assertEquals(MediaListSideEffect.ReloadItems, viewModel.sideEffects.first())
            assertEquals(true, viewModel.state.value.refreshing)

            repository.onListRefreshed(AppError.Network())
            assertEquals(MediaListSideEffect.RefreshFailed(LoadFailure.Offline), viewModel.sideEffects.first())
            assertEquals(false, viewModel.state.value.refreshing)
        }
        endScreen()
    }

    @Test
    fun onlyAViewerCanEditAnEntry() = runViewModelTest {
        val viewModel = shown(MediaListKind.RECOMMENDATIONS)
        assertEquals(false, viewModel.state.value.canEdit)

        session.state.value = SessionState.LoggedIn(viewerId = 7)
        runCurrent()

        assertEquals(true, viewModel.state.value.canEdit)
        endScreen()
    }

    @Test
    fun eachClickLeadsSomewhere() = runViewModelTest {
        val viewModel = shown(MediaListKind.RECOMMENDATIONS)
        val sideEffects = mapOf(
            MediaListEvent.TitleClicked(8) to MediaListSideEffect.OpenMedia(8),
            MediaListEvent.PersonClicked(PersonKind.STAFF, 3) to MediaListSideEffect.OpenPerson(PersonKind.STAFF, 3),
            MediaListEvent.EditEntryClicked(8) to MediaListSideEffect.OpenEditEntry(8),
            MediaListEvent.VoiceActorsClicked to MediaListSideEffect.OpenSettings,
            MediaListEvent.BackClicked to MediaListSideEffect.GoBack,
        )

        for ((event, sideEffect) in sideEffects) {
            viewModel.onEvent(event)
            assertEquals(sideEffect, viewModel.sideEffects.first())
        }
        endScreen()
    }

    private fun TestScope.shown(kind: MediaListKind): MediaListViewModel =
        MediaListViewModel(testMedia.id, kind, repository, settings, session).also {
            show(it)
            runCurrent()
        }

    private fun TestScope.show(viewModel: MediaListViewModel) {
        screen = launch { viewModel.state.collect {} }
    }

    private fun endScreen() {
        screen?.cancel()
    }
}
