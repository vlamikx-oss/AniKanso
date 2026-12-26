// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZone
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class MediaViewModelTest {

    private val session = FakeSession()
    private val repository = FakeMediaRepository()

    private val shown = MediaPage.Shown(testMedia, TitleLanguage.ENGLISH, testTop)
    private val fresh = Cached.Content(shown, refreshing = false)
    private val page = MediaState.Page(
        media = testMedia,
        titleLanguage = TitleLanguage.ENGLISH,
        top = TopContent.Loaded(testTop),
        now = TestStart,
        timeZone = TestTimeZone,
    )

    @Test
    fun nothingShowsUntilTheDeviceHasBeenReadAndThenThePageDoes() = runViewModelTest {
        viewModel().test {
            assertEquals(MediaState.Opening, awaitState())

            repository.page.emit(fresh)

            assertEquals(page, awaitState())
        }
        assertEquals(listOf(testMedia.id to false), repository.loads)
    }

    @Test
    fun aCardFromAListShowsWhileTheTopIsFetched() = runViewModelTest {
        val card = shown.copy(top = null)
        val viewModel = openedWith(Cached.Content(card, refreshing = true))
        assertEquals(page.copy(top = TopContent.Loading), viewModel.state.value)

        repository.page.emit(Cached.Content(card, refreshing = false, failure = AppError.Network()))
        runCurrent()
        assertEquals(page.copy(top = TopContent.Failed(LoadFailure.Offline)), viewModel.state.value)

        repository.page.emit(Cached.Content(card, refreshing = false, failure = AppError.NotFound()))
        runCurrent()
        assertEquals(page.copy(top = TopContent.NotFound), viewModel.state.value)
    }

    @Test
    fun withNothingStoredItSaysWhyAndRetries() = runViewModelTest {
        val viewModel = openedWith(Cached.Loading)
        assertEquals(MediaState.Loading, viewModel.state.value)

        repository.page.emit(Cached.Failed(AppError.NotAnswering()))
        runCurrent()
        assertEquals(MediaState.Failed(LoadFailure.NotAnswering), viewModel.state.value)

        viewModel.onEvent(MediaEvent.Retry)
        repository.page.emit(fresh)
        runCurrent()
        assertEquals(page, viewModel.state.value)
        assertEquals(listOf(testMedia.id to false, testMedia.id to false), repository.loads)
    }

    @Test
    fun aTitleThatAniListDoesNotHaveIsNotFound() = runViewModelTest {
        val viewModel = openedWith(Cached.Failed(AppError.NotFound()))

        assertEquals(MediaState.NotFound, viewModel.state.value)
    }

    @Test
    fun aHiddenTitleOffersWhatWhoeverUsesTheAppCanDo() = runViewModelTest {
        val viewModel = openedWith(Cached.Content(MediaPage.Hidden, refreshing = false))
        assertEquals(MediaState.Hidden(isGuest = true), viewModel.state.value)

        session.state.value = SessionState.LoggedIn(viewerId = 7)
        runCurrent()
        assertEquals(MediaState.Hidden(isGuest = false), viewModel.state.value)

        repository.page.emit(fresh)
        runCurrent()
        assertEquals(page, viewModel.state.value)
    }

    @Test
    fun aRefreshShowsUntilTheNewPageIsThere() = runViewModelTest {
        val viewModel = openedWith(fresh)

        viewModel.test {
            assertEquals(page, awaitState())
            viewModel.onEvent(MediaEvent.Refresh)
            repository.page.emit(fresh.copy(refreshing = true))
            assertEquals(page.copy(refreshing = true), awaitState())

            repository.page.emit(fresh)

            assertEquals(page, awaitState())
        }
        assertEquals(listOf(testMedia.id to false, testMedia.id to true), repository.loads)
    }

    @Test
    fun aRefreshJoinsTheRequestThatIsRunning() = runViewModelTest {
        val viewModel = openedWith(fresh.copy(refreshing = true))

        viewModel.onEvent(MediaEvent.Refresh)
        runCurrent()

        assertEquals(page.copy(refreshing = true), viewModel.state.value)
        assertEquals(1, repository.loads.size)
    }

    @Test
    fun aRefreshThatFailsKeepsThePageAndSaysWhy() = runViewModelTest {
        val sideEffects = mapOf(
            AppError.Network() to MediaSideEffect.RefreshFailed(LoadFailure.Offline),
            AppError.NotFound() to MediaSideEffect.GoneFromAniList,
        )
        for ((failure, sideEffect) in sideEffects) {
            val viewModel = openedWith(fresh)
            viewModel.onEvent(MediaEvent.Refresh)
            repository.page.emit(fresh.copy(refreshing = true))
            runCurrent()

            repository.page.emit(fresh.copy(failure = failure))

            assertEquals(sideEffect, viewModel.sideEffects.first())
            assertEquals(page, viewModel.state.value)
        }
    }

    @Test
    fun aFailureNobodyAskedForIsSilent() = runViewModelTest {
        val viewModel = openedWith(fresh)

        viewModel.test {
            assertEquals(page, awaitState())
            repository.page.emit(fresh.copy(failure = AppError.Network()))
            runCurrent()
        }
    }

    @Test
    fun aRevealLastsForTheVisit() = runViewModelTest {
        val viewModel = openedWith(fresh)

        viewModel.onEvent(MediaEvent.BlurredClicked)
        repository.page.emit(fresh.copy(refreshing = true))
        runCurrent()
        assertEquals(page.copy(revealed = true), viewModel.state.value)

        assertEquals(page, openedWith(fresh).state.value)
    }

    @Test
    fun whatIsUnfoldedStaysSoForTheVisit() = runViewModelTest {
        val viewModel = openedWith(fresh)

        viewModel.onEvent(MediaEvent.SynopsisToggled)
        viewModel.onEvent(MediaEvent.SpoilerClicked(1))
        viewModel.onEvent(MediaEvent.InfoToggled)
        viewModel.onEvent(MediaEvent.AllTagsToggled)
        viewModel.onEvent(MediaEvent.SpoilerTagsToggled)
        repository.page.emit(fresh.copy(refreshing = true))
        runCurrent()
        val all =
            Unfolded(synopsis = true, spoilers = persistentSetOf(1), info = true, allTags = true, spoilerTags = true)
        assertEquals(page.copy(unfolded = all), viewModel.state.value)

        viewModel.onEvent(MediaEvent.SynopsisToggled)
        viewModel.onEvent(MediaEvent.InfoToggled)
        viewModel.onEvent(MediaEvent.AllTagsToggled)
        viewModel.onEvent(MediaEvent.SpoilerTagsToggled)
        assertEquals(page.copy(unfolded = Unfolded(spoilers = persistentSetOf(1))), viewModel.state.value)
    }

    @Test
    fun theSpoilersOfANewSynopsisAreHiddenAgain() = runViewModelTest {
        val viewModel = openedWith(fresh)
        viewModel.onEvent(MediaEvent.SynopsisToggled)
        viewModel.onEvent(MediaEvent.SpoilerClicked(0))

        val top = testTop.copy(description = "Another one")
        repository.page.emit(fresh.copy(value = shown.copy(top = top)))
        runCurrent()

        assertEquals(
            page.copy(top = TopContent.Loaded(top), unfolded = Unfolded(synopsis = true)),
            viewModel.state.value,
        )
    }

    @Test
    fun genresAndTagsAndTheSeasonAndLinksLeadThere() = runViewModelTest {
        val top = testTop.copy(season = Season(MediaSeason.WINTER, 2026))
        val viewModel = openedWith(fresh.copy(value = shown.copy(top = top)))
        val sideEffects = mapOf(
            MediaEvent.GenreClicked("Drama") to MediaSideEffect.OpenGenre(MediaType.ANIME, "Drama"),
            MediaEvent.TagClicked("Food") to MediaSideEffect.OpenTag(MediaType.ANIME, "Food"),
            MediaEvent.SeasonClicked to MediaSideEffect.OpenSeason(Season(MediaSeason.WINTER, 2026)),
            MediaEvent.LinkClicked("https://example.com/") to MediaSideEffect.OpenPage("https://example.com/"),
        )
        for ((event, sideEffect) in sideEffects) {
            viewModel.onEvent(event)
            assertEquals(sideEffect, viewModel.sideEffects.first())
        }
    }

    @Test
    fun theCountdownFollowsTheMinutes() = runViewModelTest {
        val viewModel = openedWith(fresh)
        advanceTimeBy(1.minutes)

        viewModel.onEvent(MediaEvent.MinutePassed)

        assertEquals(page.copy(now = TestStart + 1.minutes), viewModel.state.value)
    }

    @Test
    fun theLinkIsThatOfTheType() = runViewModelTest {
        val links = mapOf(
            MediaType.ANIME to "https://anilist.co/anime/7",
            MediaType.MANGA to "https://anilist.co/manga/7",
        )
        for ((type, link) in links) {
            val viewModel = openedWith(fresh.copy(value = shown.copy(media = testMedia.copy(type = type))))

            viewModel.onEvent(MediaEvent.OpenOnAniListClicked)
            assertEquals(MediaSideEffect.OpenPage(link), viewModel.sideEffects.first())
            viewModel.onEvent(MediaEvent.ShareClicked)
            assertEquals(MediaSideEffect.ShareLink(link), viewModel.sideEffects.first())
        }
    }

    @Test
    fun theOtherButtonsLeadElsewhere() = runViewModelTest {
        val viewModel = openedWith(fresh)
        val sideEffects = mapOf(
            MediaEvent.BackClicked to MediaSideEffect.GoBack,
            MediaEvent.LogInClicked to MediaSideEffect.OpenLogin,
            MediaEvent.SettingsClicked to MediaSideEffect.OpenSettings,
        )
        for ((event, sideEffect) in sideEffects) {
            viewModel.onEvent(event)
            assertEquals(sideEffect, viewModel.sideEffects.first())
        }
    }

    private fun TestScope.viewModel() =
        MediaViewModel(testMedia.id, repository, session, testClock(), TestTimeZoneProvider)

    private suspend fun TestScope.openedWith(page: Cached<MediaPage>): MediaViewModel {
        repository.page.emit(page)
        return viewModel().also { runCurrent() }
    }
}
