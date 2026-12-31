// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class ProfileViewModelTest {

    private val session = FakeSession(SessionState.LoggedIn(viewerId = 7))
    private val repository = FakeProfileRepository(testViewer)
    private val favourites = FakeFavouritesRepository()
    private val fresh = Cached.Content(testStats, refreshing = false)
    private val page = ProfileState.Viewer(viewer = testViewer, stats = testTotals)

    @Test
    fun aGuestSeesTheLoginCardAndNothingIsFetched() = runViewModelTest {
        val viewModel = ProfileViewModel(FakeSession(), repository, favourites)

        viewModel.test {
            assertEquals(ProfileState.Guest, awaitState())
            viewModel.onEvent(ProfileEvent.Shown)
            viewModel.onEvent(ProfileEvent.Refresh)
            runCurrent()
        }
        assertEquals(emptyList(), repository.loads)
    }

    @Test
    fun aViewerSeesPlaceholdersAndThenTheirPage() = runViewModelTest {
        val viewModel = ProfileViewModel(session, repository, favourites)

        viewModel.test {
            assertEquals(ProfileState.Viewer(), awaitState())
            viewModel.onEvent(ProfileEvent.Shown)
            assertEquals(ProfileState.Viewer(viewer = testViewer), awaitState())

            repository.stats.emit(fresh)

            assertEquals(page, awaitState())
        }
        assertEquals(listOf(false), repository.loads)
    }

    @Test
    fun comingBackChecksTheStatsAgainUnlessTheyAreBeingFetched() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.onEvent(ProfileEvent.Shown)
        runCurrent()
        assertEquals(listOf(false, false), repository.loads)

        repository.stats.emit(fresh.copy(refreshing = true))
        runCurrent()
        viewModel.onEvent(ProfileEvent.Shown)
        runCurrent()
        assertEquals(listOf(false, false), repository.loads)
    }

    @Test
    fun aRefreshShowsUntilTheNewStatsAreThere() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            assertEquals(page, awaitState())
            viewModel.onEvent(ProfileEvent.Refresh)
            repository.stats.emit(fresh.copy(refreshing = true))
            assertEquals(page.copy(refreshing = true), awaitState())

            repository.stats.emit(fresh)

            assertEquals(page, awaitState())
        }
        assertEquals(listOf(false, true), repository.loads)
    }

    /** A Favourite added on AniList's site would show only days later otherwise. */
    @Test
    fun aRefreshFetchesTheFavouritesTooAndSaysNothingWhenThatFails() = runViewModelTest {
        favourites.refreshResult = Result.failure(AppError.Network())
        val viewModel = shownViewModel()
        assertEquals(0, favourites.refreshes)

        viewModel.test {
            awaitState()
            viewModel.onEvent(ProfileEvent.Refresh)
            repository.stats.emit(fresh.copy(refreshing = true))
            awaitState()
            repository.stats.emit(fresh)
            assertEquals(page, awaitState())
        }
        assertEquals(1, favourites.refreshes)
    }

    @Test
    fun aRefreshThatFailsKeepsTheStatsAndSaysWhy() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            awaitState()
            viewModel.onEvent(ProfileEvent.Refresh)
            repository.stats.emit(fresh.copy(refreshing = true))
            awaitState()

            repository.stats.emit(fresh.copy(failure = AppError.Network()))

            assertEquals(page, awaitState())
            assertEquals(ProfileSideEffect.RefreshFailed(LoadFailure.Offline), awaitSideEffect())
        }
    }

    @Test
    fun aFailureNobodyAskedForIsSilent() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            assertEquals(page, awaitState())
            repository.stats.emit(fresh.copy(failure = AppError.Network()))
            runCurrent()
        }
    }

    @Test
    fun aFailureWithNothingStoredIsShownAndCanBeRetried() = runViewModelTest {
        repository.stats.emit(Cached.Failed(AppError.NotAnswering()))
        val viewModel = shownViewModel()
        assertEquals(page.copy(stats = StatsContent.Failed(LoadFailure.NotAnswering)), viewModel.state.value)

        viewModel.onEvent(ProfileEvent.Retry)
        repository.stats.emit(fresh)
        runCurrent()

        assertEquals(page, viewModel.state.value)
        assertEquals(listOf(false, false), repository.loads)
    }

    @Test
    fun aLapsedSessionShowsWhatIsStoredAndFetchesNothing() = runViewModelTest {
        session.state.value = SessionState.Lapsed(viewerId = 7)
        repository.stored.value = testStats
        val viewModel = ProfileViewModel(session, repository, favourites)

        viewModel.onEvent(ProfileEvent.Shown)
        runCurrent()

        assertEquals(page.copy(lapsed = true), viewModel.state.value)
        assertEquals(emptyList(), repository.loads)
    }

    @Test
    fun aLapsedSessionWithNothingStoredShowsNoStats() = runViewModelTest {
        session.state.value = SessionState.Lapsed(viewerId = 7)
        val viewModel = ProfileViewModel(session, repository, favourites)

        viewModel.onEvent(ProfileEvent.Shown)
        runCurrent()

        assertEquals(page.copy(lapsed = true, stats = StatsContent.Missing), viewModel.state.value)
    }

    @Test
    fun aRefreshWhileLapsedAsksToLogIn() = runViewModelTest {
        session.state.value = SessionState.Lapsed(viewerId = 7)
        repository.stored.value = testStats
        val viewModel = ProfileViewModel(session, repository, favourites)
        viewModel.onEvent(ProfileEvent.Shown)
        runCurrent()

        viewModel.test {
            val lapsed = awaitState()
            viewModel.onEvent(ProfileEvent.Refresh)

            assertEquals(lapsed.asViewer().copy(refreshing = true), awaitState())
            assertEquals(ProfileSideEffect.LogInToRefresh, awaitSideEffect())
            assertEquals(lapsed, awaitState())
        }
        assertEquals(emptyList(), repository.loads)
    }

    @Test
    fun aRefreshBeforeTheViewerIsKnownEnds() = runViewModelTest {
        repository.viewer.value = null
        val viewModel = ProfileViewModel(session, repository, favourites)

        viewModel.test {
            assertEquals(ProfileState.Viewer(), awaitState())
            viewModel.onEvent(ProfileEvent.Refresh)
            assertEquals(ProfileState.Viewer(refreshing = true), awaitState())
            assertEquals(ProfileState.Viewer(), awaitState())
        }
    }

    @Test
    fun theStatsStayWhenTheSessionLapses() = runViewModelTest {
        val viewModel = shownViewModel()
        repository.stored.value = testStats

        viewModel.test {
            assertEquals(page, awaitState())
            session.state.value = SessionState.Lapsed(viewerId = 7)
            assertEquals(page.copy(lapsed = true), awaitState())
            runCurrent()
        }
    }

    @Test
    fun aLogoutLeavesAGuestAndALoginLoadsTheStats() = runViewModelTest {
        val viewModel = shownViewModel()

        session.state.value = SessionState.Guest
        runCurrent()
        assertEquals(ProfileState.Guest, viewModel.state.value)

        session.state.value = SessionState.LoggedIn(viewerId = 8)
        runCurrent()
        assertEquals(page, viewModel.state.value)
        assertEquals(listOf(false, false), repository.loads)
    }

    @Test
    fun theFirstFavouriteAnimeShowAlsoWhileLapsedAndGoWithTheViewer() = runViewModelTest {
        favourites.anime.value = PreviewFavouriteAnime.take(2)
        val viewModel = shownViewModel()
        val first = PreviewFavouriteAnime.take(2).toImmutableList()
        assertEquals(page.copy(favourites = first), viewModel.state.value)

        session.state.value = SessionState.Lapsed(viewerId = 7)
        runCurrent()
        assertEquals(first, viewModel.state.value.asViewer().favourites)

        session.state.value = SessionState.Guest
        runCurrent()
        assertEquals(ProfileState.Guest, viewModel.state.value)
        // They are read from the device alone.
        assertEquals(emptyList(), favourites.loads)
    }

    @Test
    fun theButtonsLeadOut() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            awaitState()
            viewModel.onEvent(ProfileEvent.SettingsClicked)
            assertEquals(ProfileSideEffect.OpenSettings, awaitSideEffect())
            viewModel.onEvent(ProfileEvent.LogInClicked)
            assertEquals(ProfileSideEffect.OpenLogin, awaitSideEffect())
            viewModel.onEvent(ProfileEvent.StatsClicked(MediaType.MANGA))
            assertEquals(ProfileSideEffect.OpenStats(MediaType.MANGA), awaitSideEffect())
            viewModel.onEvent(ProfileEvent.OpenOnAniListClicked)
            assertEquals(ProfileSideEffect.OpenPage("https://anilist.co/user/7"), awaitSideEffect())
            viewModel.onEvent(ProfileEvent.FavouritesClicked)
            assertEquals(ProfileSideEffect.OpenFavourites, awaitSideEffect())
        }
    }

    /** Profile on screen with what the repository gives, which is fresh Stats unless the test sent something else. */
    private suspend fun TestScope.shownViewModel(): ProfileViewModel {
        if (repository.stats.replayCache.isEmpty()) repository.stats.emit(fresh)
        return ProfileViewModel(session, repository, favourites).also {
            it.onEvent(ProfileEvent.Shown)
            runCurrent()
        }
    }

    private fun ProfileState.asViewer() = this as ProfileState.Viewer
}
