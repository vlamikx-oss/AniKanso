// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZone
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.HeartState
import dev.vlamikx.anikanso.core.ui.HeartTaps
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryEntryActions
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.profile.testing.FakeFavourites
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class MediaViewModelTest {

    private val session = FakeSession()
    private val settings = FakeDeviceSettings()
    private val repository = FakeMediaRepository()
    private val favourites = FakeFavourites().apply { hasViewer.value = false }

    private val posted = mutableListOf<AppMessage>()

    /** Collects the state while the page of [openedWith] is on screen. */
    private var screen: Job? = null

    private val shown = MediaPage.Shown(testMedia, TitleLanguage.ENGLISH, testTop)
    private val fresh = Cached.Content(shown, refreshing = false)
    private val page = MediaState.Page(
        media = testMedia,
        titleLanguage = TitleLanguage.ENGLISH,
        top = TopContent.Loaded(testTop),
        now = TestStart,
        timeZone = TestTimeZone,
        entry = EntryContent.Guest,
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
        // A Viewer has a Library.
        assertEquals(page.copy(canEdit = true, entry = EntryContent.NotInLibrary), viewModel.state.value)
    }

    @Test
    fun aRefreshShowsUntilTheNewPageIsThere() = runViewModelTest {
        val viewModel = near(sections)
        val page = page.copy(lower = LowerContent(testSections))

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
            val viewModel = near(sections)
            viewModel.onEvent(MediaEvent.Refresh)
            repository.page.emit(fresh.copy(refreshing = true))
            runCurrent()

            repository.page.emit(fresh.copy(failure = failure))

            assertEquals(sideEffect, viewModel.sideEffects.first())
            assertEquals(page.copy(lower = LowerContent(testSections)), viewModel.state.value)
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
            MediaEvent.TitleClicked(8) to MediaSideEffect.OpenMedia(8),
            MediaEvent.PersonClicked(PersonKind.STUDIO, 3) to MediaSideEffect.OpenPerson(PersonKind.STUDIO, 3),
            MediaEvent.EditEntryClicked(8) to MediaSideEffect.OpenEditEntry(8),
            MediaEvent.SeeAllClicked(MediaListKind.STAFF) to
                MediaSideEffect.OpenList(testMedia.id, MediaListKind.STAFF),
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

    private val sections = Cached.Content(testSections, refreshing = false)

    @Test
    fun nothingAsksForTheLowerSectionsUntilSomeoneIsNearThemAndThenOnce() = runViewModelTest {
        val viewModel = openedWith(fresh)
        assertEquals(emptyList(), repository.sectionLoads)
        assertEquals(true, viewModel.shownPage().lower.isLoading)

        viewModel.onEvent(MediaEvent.LowerSectionsNear)
        repository.sections.emit(sections)
        viewModel.onEvent(MediaEvent.LowerSectionsNear)
        runCurrent()

        assertEquals(page.copy(lower = LowerContent(testSections)), viewModel.state.value)
        assertEquals(listOf(VoiceActorLanguage.JAPANESE to false), repository.sectionLoads)
        // They stay when the page changes.
        repository.page.emit(fresh.copy(refreshing = true))
        runCurrent()
        assertEquals(LowerContent(testSections), viewModel.shownPage().lower)
    }

    @Test
    fun anotherVoiceActorLanguageLoadsThemAnewWhileThePageShows() = runViewModelTest {
        val viewModel = near(sections)

        settings.voiceActorLanguage.value = VoiceActorLanguage.KOREAN
        repository.sections.emit(sections.copy(testSections.copy(characters = null), refreshing = true))
        runCurrent()

        assertEquals(
            listOf(VoiceActorLanguage.JAPANESE to false, VoiceActorLanguage.KOREAN to false),
            repository.sectionLoads,
        )
        assertEquals(LowerContent(testSections.copy(characters = null)), viewModel.shownPage().lower)
        assertEquals(true, viewModel.shownPage().lower.isLoading)
    }

    @Test
    fun aPageThatIsCoveredFollowsTheLanguageOnceItIsBack() = runViewModelTest {
        val viewModel = near(sections)

        screen?.cancel()
        runCurrent()
        settings.voiceActorLanguage.value = VoiceActorLanguage.KOREAN
        runCurrent()
        assertEquals(1, repository.sectionLoads.size)

        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        assertEquals(VoiceActorLanguage.KOREAN to false, repository.sectionLoads.last())
        assertEquals(2, repository.sectionLoads.size)
    }

    @Test
    fun aLanguagePickedAfterARefreshIsNotOneMore() = runViewModelTest {
        val viewModel = near(sections)
        viewModel.onEvent(MediaEvent.Refresh)
        runCurrent()

        settings.voiceActorLanguage.value = VoiceActorLanguage.KOREAN
        runCurrent()

        assertEquals(VoiceActorLanguage.KOREAN to false, repository.sectionLoads.last())
    }

    @Test
    fun theLowerSectionsSayWhyTheyAreMissingAndRetry() = runViewModelTest {
        val viewModel = near(Cached.Failed(AppError.Network()))
        assertEquals(LowerContent(failure = LoadFailure.Offline), viewModel.shownPage().lower)

        viewModel.onEvent(MediaEvent.LowerSectionsRetry)
        repository.sections.emit(Cached.Loading)
        runCurrent()
        // The request is running.
        viewModel.onEvent(MediaEvent.LowerSectionsRetry)
        runCurrent()

        assertEquals(LowerContent(), viewModel.shownPage().lower)
        assertEquals(List(2) { VoiceActorLanguage.JAPANESE to false }, repository.sectionLoads)
    }

    @Test
    fun aFailureKeepsTheSectionsThatAreStored() = runViewModelTest {
        val some = testSections.copy(characters = null)
        val viewModel = near(Cached.Content(some, refreshing = false, failure = AppError.NotAnswering()))
        assertEquals(LowerContent(some, LoadFailure.NotAnswering), viewModel.shownPage().lower)

        repository.sections.emit(sections.copy(failure = AppError.NotAnswering()))
        runCurrent()
        assertEquals(LowerContent(testSections), viewModel.shownPage().lower)
    }

    @Test
    fun aRefreshAsksForBothAndEndsWithTheLaterOne() = runViewModelTest {
        val viewModel = openedWith(fresh)
        viewModel.onEvent(MediaEvent.Refresh)
        repository.sections.emit(sections.copy(refreshing = true))
        repository.page.emit(fresh)
        runCurrent()
        assertEquals(listOf(testMedia.id to false, testMedia.id to true), repository.loads)
        assertEquals(listOf(VoiceActorLanguage.JAPANESE to true), repository.sectionLoads)
        assertEquals(true, viewModel.shownPage().refreshing)

        repository.sections.emit(sections)
        runCurrent()
        assertEquals(false, viewModel.shownPage().refreshing)
    }

    @Test
    fun aRefreshThatFailsTwiceSaysSoOnce() = runViewModelTest {
        val viewModel = near(sections)

        viewModel.sideEffects.test {
            viewModel.onEvent(MediaEvent.Refresh)
            repository.page.emit(fresh.copy(failure = AppError.Network()))
            repository.sections.emit(sections.copy(failure = AppError.NotAnswering()))

            assertEquals(MediaSideEffect.RefreshFailed(LoadFailure.Offline), awaitItem())
            runCurrent()
            expectNoEvents()
        }
    }

    @Test
    fun aRefreshOfWhichTheSecondHalfFailsSaysSo() = runViewModelTest {
        val viewModel = near(sections)

        viewModel.onEvent(MediaEvent.Refresh)
        repository.page.emit(fresh)
        repository.sections.emit(sections.copy(failure = AppError.NotAnswering()))

        assertEquals(MediaSideEffect.RefreshFailed(LoadFailure.NotAnswering), viewModel.sideEffects.first())
    }

    @Test
    fun aTitleThatIsHiddenKeepsNothingFresh() = runViewModelTest {
        val viewModel = near(sections)

        repository.page.emit(Cached.Content(MediaPage.Hidden, refreshing = false))
        runCurrent()
        assertEquals(0, repository.sections.subscriptionCount.value)
        assertEquals(0, repository.themeSongs.subscriptionCount.value)

        repository.page.emit(fresh)
        viewModel.onEvent(MediaEvent.LowerSectionsNear)
        runCurrent()
        assertEquals(2, repository.sectionLoads.size)
    }

    private val songs = persistentListOf(testSong("OP1"), testSong("ED1"))

    @Test
    fun theThemeSongsAreAskedForWithTheLowerSectionsAndShowOnceTheyAreKnown() = runViewModelTest {
        val viewModel = openedWith(fresh)
        assertEquals(emptyList(), repository.themeSongLoads)

        viewModel.onEvent(MediaEvent.LowerSectionsNear)
        repository.themeSongs.emit(Cached.Loading)
        runCurrent()
        assertEquals(listOf(false), repository.themeSongLoads)
        assertEquals(LowerContent(), viewModel.shownPage().lower)

        repository.themeSongs.emit(Cached.Content(songs, refreshing = false))
        runCurrent()
        assertEquals(LowerContent(themeSongs = songs), viewModel.shownPage().lower)
        // What AniList sends doesn't take them away.
        repository.sections.emit(sections)
        runCurrent()
        assertEquals(LowerContent(testSections, themeSongs = songs), viewModel.shownPage().lower)
    }

    @Test
    fun aTitleWithoutThemeSongsShowsNone() = runViewModelTest {
        val viewModel = near(sections)

        repository.themeSongs.emit(Cached.Content(emptyList(), refreshing = false))
        runCurrent()

        assertEquals(LowerContent(testSections), viewModel.shownPage().lower)
    }

    @Test
    fun aFailureOfTheThemeSongsHidesOnlyThem() = runViewModelTest {
        val viewModel = near(sections)

        viewModel.sideEffects.test {
            repository.themeSongs.emit(Cached.Failed(AppError.Network()))
            runCurrent()

            assertEquals(LowerContent(testSections), viewModel.shownPage().lower)
            expectNoEvents()
        }
    }

    @Test
    fun aRefreshAsksForTheThemeSongsTooAndDoesNotWaitForThem() = runViewModelTest {
        val viewModel = near(sections)
        repository.themeSongs.emit(Cached.Content(songs, refreshing = false))
        runCurrent()

        viewModel.sideEffects.test {
            viewModel.onEvent(MediaEvent.Refresh)
            repository.themeSongs.emit(Cached.Content(songs, refreshing = true))
            repository.page.emit(fresh)
            repository.sections.emit(sections)
            runCurrent()
            assertEquals(listOf(false, true), repository.themeSongLoads)
            assertEquals(false, viewModel.shownPage().refreshing)

            // The one that runs is enough.
            viewModel.onEvent(MediaEvent.Refresh)
            runCurrent()
            assertEquals(2, repository.themeSongLoads.size)

            // It keeps what is stored, and nobody is told.
            repository.themeSongs.emit(Cached.Content(songs, refreshing = false, failure = AppError.NotAnswering()))
            runCurrent()
            assertEquals(songs, viewModel.shownPage().lower.themeSongs)
            expectNoEvents()
        }
    }

    @Test
    fun aCoveredPageAsksForNoThemeSongsAndTriesAgainWhenItIsBack() = runViewModelTest {
        val viewModel = near(sections)
        repository.themeSongs.emit(Cached.Failed(AppError.Network()))
        screen?.cancel()
        runCurrent()
        assertEquals(1, repository.themeSongLoads.size)

        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()

        assertEquals(listOf(false, false), repository.themeSongLoads)
    }

    @Test
    fun aRefreshThatACoveredPageCutsShortStillAsksOnReturn() = runViewModelTest {
        val viewModel = near(sections)
        repository.themeSongs.emit(Cached.Content(songs, refreshing = false))
        runCurrent()
        viewModel.onEvent(MediaEvent.Refresh)
        repository.themeSongs.emit(Cached.Content(songs, refreshing = true))
        runCurrent()

        screen?.cancel()
        runCurrent()
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()

        assertEquals(listOf(false, true, true), repository.themeSongLoads)
    }

    @Test
    fun aThemeSongOpensInTheBrowserAndTheirPartsUnfold() = runViewModelTest {
        val viewModel = near(sections)

        viewModel.onEvent(MediaEvent.AllThemeSongsToggled)
        viewModel.onEvent(MediaEvent.SpoilerThemeSongsToggled)
        assertEquals(Unfolded(allThemeSongs = true, spoilerThemeSongs = true), viewModel.shownPage().unfolded)

        viewModel.onEvent(MediaEvent.LinkClicked(songs.first().url))
        assertEquals(MediaSideEffect.OpenPage(songs.first().url), viewModel.sideEffects.first())
    }

    /** Its kind is the title's type: the ids of the kinds overlap. */
    @Test
    fun theHeartIsThereForAViewerAloneAndSaysWhetherTheTitleIsAFavourite() = runViewModelTest {
        val viewModel = openedWith(fresh)
        assertEquals(null, viewModel.shownPage().heart)

        favourites.hasViewer.value = true
        favourites.all.value = setOf(FavouriteKind.MANGA to testMedia.id)
        runCurrent()
        assertEquals(HeartState(isFavourite = false), viewModel.shownPage().heart)

        favourites.all.value = setOf(FavouriteKind.ANIME to testMedia.id)
        runCurrent()
        assertEquals(HeartState(isFavourite = true), viewModel.shownPage().heart)
    }

    @Test
    fun theHeartIsDisabledOfflineAndWhenAniListBlocksIt() = runViewModelTest {
        favourites.hasViewer.value = true
        val viewModel = openedWith(fresh)

        favourites.online.value = false
        runCurrent()
        assertEquals(HeartState(isFavourite = false, isOnline = false), viewModel.shownPage().heart)

        favourites.online.value = true
        repository.page.emit(
            Cached.Content(shown.copy(top = testTop.copy(isFavouriteBlocked = true)), refreshing = false),
        )
        runCurrent()
        assertEquals(HeartState(isFavourite = false, isBlocked = true), viewModel.shownPage().heart)
    }

    @Test
    fun aTapOnTheHeartTogglesTheTitle() = runViewModelTest {
        favourites.hasViewer.value = true
        val viewModel = openedWith(fresh)

        viewModel.onEvent(MediaEvent.HeartClicked)
        runCurrent()

        assertEquals(listOf(FavouriteKind.ANIME to testMedia.id), favourites.toggled)
        assertEquals(true, viewModel.shownPage().heart?.isFavourite)
        assertEquals(emptyList(), posted)
    }

    @Test
    fun aHeartThatFailedCanBeRetried() = runViewModelTest {
        favourites.hasViewer.value = true
        val viewModel = openedWith(fresh)
        favourites.failure = FakeFavourites.Refused
        viewModel.onEvent(MediaEvent.HeartClicked)
        runCurrent()
        assertEquals(false, viewModel.shownPage().heart?.isFavourite)

        favourites.failure = null
        checkNotNull(posted.single().action).run()
        runCurrent()

        assertEquals(true, viewModel.shownPage().heart?.isFavourite)
    }

    @Test
    fun aLapsedSessionAsksForTheLoginInstead() = runViewModelTest {
        favourites.hasViewer.value = true
        val viewModel = openedWith(fresh)
        session.state.value = SessionState.Lapsed(viewerId = 7)

        viewModel.onEvent(MediaEvent.HeartClicked)

        assertEquals(MediaSideEffect.LogInToSave, viewModel.sideEffects.first())
        assertEquals(emptyList(), favourites.toggled)
    }

    /** The page once someone is near the lower sections, of which the device has [stored]. */
    private suspend fun TestScope.near(stored: Cached<MediaSections>): MediaViewModel {
        val viewModel = openedWith(fresh)
        repository.sections.emit(stored)
        viewModel.onEvent(MediaEvent.LowerSectionsNear)
        runCurrent()
        return viewModel
    }

    private fun MediaViewModel.shownPage() = state.value as MediaState.Page

    private fun TestScope.viewModel() = MediaViewModel(
        testMedia.id,
        repository,
        settings,
        ViewerMedia(
            MediaLibrary(
                session,
                repository,
                FakeLibraryEntryActions(),
                FakeLibraryOutbox(),
                AppMessages {},
                TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
            ),
            favourites,
            HeartTaps({ posted += it }, TestDispatcherProvider(StandardTestDispatcher(testScheduler))) {
                session.state.value is SessionState.Lapsed
            },
        ),
        testClock(),
        TestTimeZoneProvider,
    )

    private suspend fun TestScope.openedWith(page: Cached<MediaPage>): MediaViewModel {
        repository.page.emit(page)
        return viewModel().also {
            // As the screen does.
            screen = backgroundScope.launch { it.state.collect {} }
            runCurrent()
        }
    }
}
