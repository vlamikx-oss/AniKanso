// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.HeartState
import dev.vlamikx.anikanso.core.ui.HeartTaps
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.credits.domain.PersonPage
import dev.vlamikx.anikanso.feature.profile.testing.FakeFavourites
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class PersonViewModelTest {

    private val session = FakeSession()
    private val settings = FakeDeviceSettings()
    private val repository = FakeCreditsRepository()

    private val favourites = FakeFavourites().apply { hasViewer.value = false }
    private val posted = mutableListOf<AppMessage>()

    /** Collects the state while the page is on screen. */
    private var screen: Job? = null

    private val loaded = PersonState(
        kind = PersonKind.CHARACTER,
        isRead = true,
        person = testCharacter,
        info = testInfo,
        nameLanguage = StaffNameLanguage.ROMAJI,
        titleLanguage = TitleLanguage.ENGLISH,
    )

    @Test
    fun itShowsTheCardFirstAndThenTheRest() = runViewModelTest {
        val viewModel = shown()
        assertEquals(PersonState(PersonKind.CHARACTER), viewModel.state.value)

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
            send(Cached.Failed(failure), person = null, info = null)
            assertEquals(loaded.copy(person = null, info = null, missing = missing), viewModel.state.value)
        }

        viewModel.onEvent(PersonEvent.Retry)
        runCurrent()

        assertEquals(listOf(JAPANESE to false, JAPANESE to false), repository.loads)
        endScreen()
    }

    @Test
    fun aRefreshShowsThatItRunsAndSaysWhenItFailed() = runViewModelTest {
        val viewModel = shown()
        send(Loaded)

        val failures = mapOf(
            AppError.Network() to PersonSideEffect.RefreshFailed(LoadFailure.Offline),
            AppError.NotFound() to PersonSideEffect.GoneFromAniList,
        )
        for ((failure, said) in failures) {
            // So that the new collection doesn't start with how the last one ended.
            repository.page.emit(page(Cached.Content(Unit, refreshing = true)))
            runCurrent()
            viewModel.onEvent(PersonEvent.Refresh)
            // A second one changes nothing.
            viewModel.onEvent(PersonEvent.Refresh)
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

        viewModel.onEvent(PersonEvent.BackClicked)

        assertEquals(PersonSideEffect.GoBack, viewModel.sideEffects.first())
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

            viewModel.onEvent(PersonEvent.TabPicked(PersonTab.Media))
            runUntilIdle()
            assertEquals(listOf(testTitle(0)), items)

            viewModel.onEvent(PersonEvent.TabPicked(PersonTab.Info))
            viewModel.onEvent(PersonEvent.TabPicked(PersonTab.Media))
            runUntilIdle()
        }
        assertEquals(listOf(JAPANESE), repository.listLoads)
        endScreen()
    }

    @Test
    fun aPageThatComesBackOnItsTitlesLoadsThemAtOnce() = runViewModelTest {
        val viewModel = shown(PersonTab.Media)

        showPaged(viewModel.media) { runUntilIdle() }

        assertEquals(PersonTab.Media, viewModel.state.value.tab)
        assertEquals(listOf(JAPANESE), repository.listLoads)
        endScreen()
    }

    @Test
    fun anotherLanguageIsFetchedOnceThePageIsBackOnScreen() = runViewModelTest {
        val viewModel = shown()
        viewModel.onEvent(PersonEvent.TabPicked(PersonTab.Media))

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

        viewModel.onEvent(PersonEvent.SpoilerNamesClicked)
        viewModel.onEvent(PersonEvent.SpoilerClicked(0))
        viewModel.onEvent(PersonEvent.PortraitClicked)
        send(Cached.Content(Unit, refreshing = true))
        val unfolded = Unfolded(spoilerNames = true, spoilers = persistentSetOf(0), portrait = true)
        assertEquals(unfolded, viewModel.state.value.unfolded)

        viewModel.onEvent(PersonEvent.PortraitClosed)
        send(Loaded, info = testInfo.copy(description = "Another"))
        assertEquals(Unfolded(spoilerNames = true), viewModel.state.value.unfolded)
        endScreen()
    }

    @Test
    fun whatIsTappedOpens() = runViewModelTest {
        val viewModel = shown()
        val url = "https://anilist.co/character/1"
        val opened = mapOf(
            PersonEvent.OpenOnAniListClicked to PersonSideEffect.OpenPage(url),
            PersonEvent.ShareClicked to PersonSideEffect.ShareLink(url),
            PersonEvent.LinkClicked("https://example.com") to PersonSideEffect.OpenPage("https://example.com"),
            PersonEvent.TitleClicked(7) to PersonSideEffect.OpenMedia(7),
            PersonEvent.PersonClicked(PersonKind.STAFF, 7) to PersonSideEffect.OpenPerson(PersonKind.STAFF, 7),
            PersonEvent.EditEntryClicked(7) to PersonSideEffect.OpenEditEntry(7),
        )
        for ((event, sideEffect) in opened) {
            viewModel.onEvent(event)
            assertEquals(sideEffect, viewModel.sideEffects.first())
        }
        endScreen()
    }

    @Test
    fun aStudioOpensOnItsTitles() = runViewModelTest {
        repository.titles = flowOf(PagingData.from(listOf(testTitle(0))))
        val viewModel = shown(kind = PersonKind.STUDIO)

        showPaged(viewModel.media) {
            runUntilIdle()
            assertEquals(listOf(testTitle(0)), items)
        }
        assertEquals(PersonTab.Media, viewModel.state.value.tab)
        assertEquals(emptyList(), viewModel.state.value.tabs)
        endScreen()
    }

    @Test
    fun charactersWaitUntilTheirTabIsOpen() = runViewModelTest {
        repository.played = flowOf(PagingData.from(listOf(testPlayed(0))))
        val viewModel = shown(kind = PersonKind.STAFF)

        showPaged(viewModel.characters) {
            runUntilIdle()
            assertEquals(emptyList(), repository.characterLoads)

            viewModel.onEvent(PersonEvent.TabPicked(PersonTab.Characters))
            runUntilIdle()
            assertEquals(listOf(testPlayed(0)), items)
        }
        assertEquals(listOf(testCharacter.id), repository.characterLoads)
        endScreen()
    }

    @Test
    fun theTabOfTheCharactersIsThereWhileThereAreSome() = runViewModelTest {
        val viewModel = shown(PersonTab.Characters, PersonKind.STAFF)
        val tabs = mapOf(true to PersonTab.Characters, false to PersonTab.Info)
        for ((hasCharacters, tab) in tabs) {
            repository.page.emit(page(Loaded).copy(hasCharacters = hasCharacters))
            runCurrent()

            assertEquals(hasCharacters, PersonTab.Characters in viewModel.state.value.tabs)
            assertEquals(tab, viewModel.state.value.tab)
        }
        endScreen()
    }

    @Test
    fun thePageOfAStaffMemberIsTheSameInEveryLanguage() = runViewModelTest {
        shown(kind = PersonKind.STAFF)

        settings.setVoiceActorLanguage(VoiceActorLanguage.ENGLISH)
        runCurrent()

        assertEquals(1, repository.loads.size)
        endScreen()
    }

    @Test
    fun staffAndStudiosHaveTheirOwnLinks() = runViewModelTest {
        for ((kind, path) in mapOf(PersonKind.STAFF to "staff", PersonKind.STUDIO to "studio")) {
            val viewModel = shown(kind = kind)
            viewModel.onEvent(PersonEvent.ShareClicked)

            assertEquals(PersonSideEffect.ShareLink("https://anilist.co/$path/1"), viewModel.sideEffects.first())
            endScreen()
        }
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

    @Test
    fun theHeartIsAViewersAndIsDisabledOfflineAndWhenAniListBlocksIt() = runViewModelTest {
        val viewModel = shown()
        send(Loaded)
        assertEquals(null, viewModel.state.value.heart)

        favourites.hasViewer.value = true
        favourites.online.value = false
        runCurrent()
        assertEquals(HeartState(isFavourite = false, isOnline = false), viewModel.state.value.heart)

        favourites.online.value = true
        send(Loaded, info = testInfo.copy(isFavouriteBlocked = true))
        assertEquals(HeartState(isFavourite = false, isBlocked = true), viewModel.state.value.heart)
        endScreen()
    }

    @Test
    fun aTapOnTheHeartTogglesTheOneOfItsKind() = runViewModelTest {
        favourites.hasViewer.value = true
        val kinds = mapOf(
            PersonKind.CHARACTER to FavouriteKind.CHARACTER,
            PersonKind.STAFF to FavouriteKind.STAFF,
            PersonKind.STUDIO to FavouriteKind.STUDIO,
        )
        for ((kind, favouriteKind) in kinds) {
            val viewModel = shown(kind = kind)
            viewModel.onEvent(PersonEvent.HeartClicked)
            runCurrent()

            assertEquals(favouriteKind to testCharacter.id, favourites.toggled.last())
            assertEquals(HeartState(isFavourite = true), viewModel.state.value.heart)
            endScreen()
        }
        assertEquals(emptyList(), posted)
    }

    @Test
    fun aHeartThatFailedCanBeRetried() = runViewModelTest {
        favourites.hasViewer.value = true
        favourites.failure = FakeFavourites.Refused
        val viewModel = shown()
        viewModel.onEvent(PersonEvent.HeartClicked)
        runCurrent()
        assertEquals(HeartState(isFavourite = false), viewModel.state.value.heart)

        favourites.failure = null
        checkNotNull(posted.single().action).run()
        runCurrent()

        assertEquals(HeartState(isFavourite = true), viewModel.state.value.heart)
        endScreen()
    }

    @Test
    fun aLapsedSessionAsksForTheLoginInstead() = runViewModelTest {
        favourites.hasViewer.value = true
        session.state.value = SessionState.Lapsed(viewerId = 7)
        val viewModel = shown()

        viewModel.onEvent(PersonEvent.HeartClicked)

        assertEquals(PersonSideEffect.LogInToSave, viewModel.sideEffects.first())
        assertEquals(emptyList(), favourites.toggled)
        endScreen()
    }

    private fun TestScope.shown(
        tab: PersonTab = PersonTab.Info,
        kind: PersonKind = PersonKind.CHARACTER,
    ): PersonViewModel = PersonViewModel(
        kind,
        testCharacter.id,
        tab,
        repository,
        settings,
        ViewerCredits(
            session,
            favourites,
            HeartTaps({ posted += it }, TestDispatcherProvider(StandardTestDispatcher(testScheduler))) {
                session.state.value is SessionState.Lapsed
            },
        ),
    ).also {
        show(it)
        runCurrent()
    }

    private fun TestScope.show(viewModel: PersonViewModel) {
        screen = launch { viewModel.state.collect {} }
    }

    private fun endScreen() {
        screen?.cancel()
    }

    private suspend fun TestScope.send(
        whole: Cached<Unit>,
        person: PersonCard? = testCharacter,
        info: PersonInfo? = testInfo,
    ) {
        repository.page.emit(page(whole, person, info))
        runCurrent()
    }

    private fun page(whole: Cached<Unit>, person: PersonCard? = testCharacter, info: PersonInfo? = testInfo) =
        PersonPage(person, info, whole, StaffNameLanguage.ROMAJI, TitleLanguage.ENGLISH)
}

private val JAPANESE = VoiceActorLanguage.JAPANESE
private val Loaded = Cached.Content(Unit, refreshing = false)
