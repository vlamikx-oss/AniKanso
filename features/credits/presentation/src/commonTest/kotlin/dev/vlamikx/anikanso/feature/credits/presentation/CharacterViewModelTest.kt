// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.credits.domain.CharacterInfo
import dev.vlamikx.anikanso.feature.credits.domain.CharacterPage
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class CharacterViewModelTest {

    private val session = FakeSession()
    private val settings = FakeDeviceSettings()
    private val repository = FakeCreditsRepository()

    /** Collects the state while the page is on screen. */
    private var screen: Job? = null

    private val loaded = CharacterState(
        isRead = true,
        character = testCharacter,
        info = testInfo,
        nameLanguage = StaffNameLanguage.ROMAJI,
        titleLanguage = TitleLanguage.ENGLISH,
    )

    @Test
    fun itShowsTheCardFirstAndThenTheRest() = runViewModelTest {
        val viewModel = shown()
        assertEquals(CharacterState(), viewModel.state.value)

        send(Cached.Loading, info = null)
        assertEquals(loaded.copy(info = null), viewModel.state.value)

        send(Loaded)
        assertEquals(loaded, viewModel.state.value)
        endScreen()
    }

    @Test
    fun whatIsMissingSaysWhyAndIsFetchedAgain() = runViewModelTest {
        val viewModel = shown()
        val failures = mapOf(
            AppError.Network() to Missing.Failed(LoadFailure.Offline),
            AppError.NotFound() to Missing.NotFound,
        )
        for ((failure, missing) in failures) {
            send(Cached.Failed(failure), character = null, info = null)
            assertEquals(loaded.copy(character = null, info = null, missing = missing), viewModel.state.value)
        }

        viewModel.onEvent(CharacterEvent.Retry)
        runCurrent()

        assertEquals(listOf(JAPANESE to false, JAPANESE to false), repository.loads)
        endScreen()
    }

    @Test
    fun aRefreshShowsThatItRunsAndSaysWhenItFailed() = runViewModelTest {
        val viewModel = shown()
        send(Loaded)

        val failures = mapOf(
            AppError.Network() to CharacterSideEffect.RefreshFailed(LoadFailure.Offline),
            AppError.NotFound() to CharacterSideEffect.GoneFromAniList,
        )
        for ((failure, said) in failures) {
            // So that the new collection doesn't start with how the last one ended.
            repository.page.emit(page(Cached.Content(Unit, refreshing = true)))
            runCurrent()
            viewModel.onEvent(CharacterEvent.Refresh)
            // A second one changes nothing.
            viewModel.onEvent(CharacterEvent.Refresh)
            runCurrent()
            assertEquals(loaded.copy(refreshing = true), viewModel.state.value)

            send(Cached.Content(Unit, refreshing = false, failure))
            assertEquals(said, viewModel.sideEffects.first())
            assertEquals(loaded, viewModel.state.value)
        }
        endScreen()
    }

    @Test
    fun aRefreshThatNobodyAskedForFailsQuietly() = runViewModelTest {
        val viewModel = shown()
        send(Cached.Content(Unit, refreshing = false, AppError.Network()))

        viewModel.onEvent(CharacterEvent.BackClicked)

        assertEquals(CharacterSideEffect.GoBack, viewModel.sideEffects.first())
        assertEquals(loaded, viewModel.state.value)
        endScreen()
    }

    @Test
    fun theTitlesWaitUntilTheirTabIsOpen() = runViewModelTest {
        repository.titles = flowOf(PagingData.from(listOf(testTitle(0))))
        val viewModel = shown()
        send(Loaded)

        showPaged(viewModel.media) {
            runUntilIdle()
            assertEquals(emptyList(), repository.listLoads)

            viewModel.onEvent(CharacterEvent.TabPicked(CharacterTab.Media))
            runUntilIdle()
            assertEquals(listOf(testTitle(0)), items)

            viewModel.onEvent(CharacterEvent.TabPicked(CharacterTab.Info))
            viewModel.onEvent(CharacterEvent.TabPicked(CharacterTab.Media))
            runUntilIdle()
        }
        assertEquals(listOf(JAPANESE), repository.listLoads)
        endScreen()
    }

    @Test
    fun aPageThatComesBackOnItsTitlesLoadsThemAtOnce() = runViewModelTest {
        val viewModel = shown(CharacterTab.Media)

        showPaged(viewModel.media) { runUntilIdle() }

        assertEquals(CharacterTab.Media, viewModel.state.value.tab)
        assertEquals(listOf(JAPANESE), repository.listLoads)
        endScreen()
    }

    @Test
    fun anotherLanguageIsFetchedOnceThePageIsBackOnScreen() = runViewModelTest {
        val viewModel = shown()
        viewModel.onEvent(CharacterEvent.TabPicked(CharacterTab.Media))

        showPaged(viewModel.media) {
            runUntilIdle()
            // The Settings cover it.
            endScreen()
            settings.setVoiceActorLanguage(VoiceActorLanguage.ENGLISH)
            runUntilIdle()
            assertEquals(1, repository.loads.size)

            show(viewModel)
            runUntilIdle()
        }

        assertEquals(listOf(JAPANESE, VoiceActorLanguage.ENGLISH), repository.listLoads)
        assertEquals(listOf(JAPANESE to false, VoiceActorLanguage.ENGLISH to false), repository.loads)
        endScreen()
    }

    @Test
    fun thePageThatWaitsForItsTitlesDoesNotCountAsShown() = runViewModelTest {
        val viewModel = shown()

        showPaged(viewModel.media) {
            runUntilIdle()
            endScreen()
            settings.setVoiceActorLanguage(VoiceActorLanguage.ENGLISH)
            runUntilIdle()
        }

        assertEquals(1, repository.loads.size)
    }

    @Test
    fun spoilersStayShownUntilTheDescriptionIsAnother() = runViewModelTest {
        val viewModel = shown()
        send(Loaded)

        viewModel.onEvent(CharacterEvent.SpoilerNamesClicked)
        viewModel.onEvent(CharacterEvent.SpoilerClicked(0))
        viewModel.onEvent(CharacterEvent.PortraitClicked)
        send(Cached.Content(Unit, refreshing = true))
        val unfolded = Unfolded(spoilerNames = true, spoilers = persistentSetOf(0), portrait = true)
        assertEquals(unfolded, viewModel.state.value.unfolded)

        viewModel.onEvent(CharacterEvent.PortraitClosed)
        send(Loaded, info = testInfo.copy(description = "Another"))
        assertEquals(Unfolded(spoilerNames = true), viewModel.state.value.unfolded)
        endScreen()
    }

    @Test
    fun whatIsTappedOpens() = runViewModelTest {
        val viewModel = shown()
        val url = "https://anilist.co/character/1"
        val opened = mapOf(
            CharacterEvent.OpenOnAniListClicked to CharacterSideEffect.OpenPage(url),
            CharacterEvent.ShareClicked to CharacterSideEffect.ShareLink(url),
            CharacterEvent.LinkClicked("https://example.com") to CharacterSideEffect.OpenPage("https://example.com"),
            CharacterEvent.TitleClicked(7) to CharacterSideEffect.OpenMedia(7),
            CharacterEvent.EditEntryClicked(7) to CharacterSideEffect.OpenEditEntry(7),
        )
        for ((event, sideEffect) in opened) {
            viewModel.onEvent(event)
            assertEquals(sideEffect, viewModel.sideEffects.first())
        }
        endScreen()
    }

    @Test
    fun onlyAViewerCanEditAnEntry() = runViewModelTest {
        val viewModel = shown()
        assertEquals(false, viewModel.state.value.canEdit)

        session.state.value = SessionState.LoggedIn(viewerId = 7)
        runCurrent()

        assertEquals(true, viewModel.state.value.canEdit)
        endScreen()
    }

    private fun TestScope.shown(tab: CharacterTab = CharacterTab.Info): CharacterViewModel =
        CharacterViewModel(testCharacter.id, tab, repository, settings, session).also {
            show(it)
            runCurrent()
        }

    private fun TestScope.show(viewModel: CharacterViewModel) {
        screen = launch { viewModel.state.collect {} }
    }

    private fun endScreen() {
        screen?.cancel()
    }

    private suspend fun TestScope.send(
        whole: Cached<Unit>,
        character: PersonCard? = testCharacter,
        info: CharacterInfo? = testInfo,
    ) {
        repository.page.emit(page(whole, character, info))
        runCurrent()
    }

    private fun page(whole: Cached<Unit>, character: PersonCard? = testCharacter, info: CharacterInfo? = testInfo) =
        CharacterPage(character, info, whole, StaffNameLanguage.ROMAJI, TitleLanguage.ENGLISH)
}

private val JAPANESE = VoiceActorLanguage.JAPANESE
private val Loaded = Cached.Content(Unit, refreshing = false)
