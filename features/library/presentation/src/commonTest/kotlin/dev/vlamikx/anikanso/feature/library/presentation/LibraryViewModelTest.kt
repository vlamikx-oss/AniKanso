// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.common.SyncStatus
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.FakeSync
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.domain.LibrarySelection
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class LibraryViewModelTest {

    private val session = FakeSession(SessionState.LoggedIn(viewerId = 7))
    private val repository = FakeLibraryRepository()
    private var settings = FakeLibrarySettings()
    private val deviceSettings = FakeDeviceSettings()
    private val sync = FakeSync()

    private val watching = libraryRow(id = 1, MediaListStatus.CURRENT)
    private val planned = libraryRow(id = 2, MediaListStatus.PLANNING)
    private val manga = libraryRow(id = 3, MediaListStatus.COMPLETED, MediaType.MANGA)

    @Test
    fun aGuestSeesTheLoginCardUntilTheyLogInAndAfterTheyLogOut() = runViewModelTest {
        session.state.value = SessionState.Guest
        val viewModel = openViewModel()
        assertEquals(LibraryState.Guest, viewModel.state.value)

        session.state.value = SessionState.LoggedIn(viewerId = 7)
        runCurrent()
        assertEquals(LibraryContent.Loading, viewModel.page.content)

        session.state.value = SessionState.Guest
        runCurrent()
        assertEquals(LibraryState.Guest, viewModel.state.value)
        viewModel.onEvent(LibraryEvent.LogInClicked)
        viewModel.test {
            awaitState()
            assertEquals(LibrarySideEffect.OpenLogin, awaitSideEffect())
        }
    }

    @Test
    fun itOpensOnTheTypeAndTabLastUsed() = runViewModelTest {
        val planning = LibraryTab.Status(MediaListStatus.PLANNING)
        settings = FakeLibrarySettings(LibrarySelection(MediaType.ANIME, mapOf(MediaType.ANIME to planning)))
        repository.rows.value = listOf(watching, planned)

        val page = openViewModel().page

        assertEquals(MediaType.ANIME, page.type)
        assertEquals(planning, page.loaded.selected)
        assertEquals(listOf(2), page.shownIds)
    }

    @Test
    fun aRowIsInTheViewersOptions() = runViewModelTest {
        repository.rows.value = listOf(watching)

        val expected = LibraryItem(
            media = watching.media,
            status = MediaListStatus.CURRENT,
            progress = 3,
            scoreRaw = 60,
            scoreFormat = ScoreFormat.POINT_5,
            titleLanguage = TitleLanguage.ENGLISH,
            airedEpisodes = 5,
        )
        assertEquals(persistentListOf(expected), openViewModel().page.loaded.items)
    }

    @Test
    fun whatIsPickedIsKeptForEachType() = runViewModelTest {
        repository.rows.value = listOf(watching, planned, manga)
        val viewModel = openViewModel()
        assertEquals(listOf(1), viewModel.page.shownIds)

        viewModel.onEvent(LibraryEvent.TabPicked(LibraryTab.Status(MediaListStatus.PLANNING)))
        runCurrent()
        assertEquals(listOf(2), viewModel.page.shownIds)

        viewModel.onEvent(LibraryEvent.TypePicked(MediaType.MANGA))
        runCurrent()
        assertEquals(MediaType.MANGA, viewModel.page.type)
        assertEquals(listOf(3), viewModel.page.shownIds)

        viewModel.onEvent(LibraryEvent.TypePicked(MediaType.ANIME))
        runCurrent()
        assertEquals(listOf(2), viewModel.page.shownIds)
        val kept = mapOf<MediaType, LibraryTab>(MediaType.ANIME to LibraryTab.Status(MediaListStatus.PLANNING))
        assertEquals(LibrarySelection(MediaType.ANIME, kept), settings.selection.value)
    }

    @Test
    fun aTypeWithNothingInItIsEmptyAndLeadsToDiscover() = runViewModelTest {
        repository.rows.value = listOf(manga)
        val viewModel = openViewModel()
        assertEquals(LibraryContent.Empty, viewModel.page.content)

        viewModel.onEvent(LibraryEvent.BrowseDiscoverClicked)
        viewModel.test {
            awaitState()
            assertEquals(LibrarySideEffect.OpenDiscover, awaitSideEffect())
        }
    }

    @Test
    fun theFirstSyncShowsPlaceholdersAndThenItsFailureWithRetry() = runViewModelTest {
        val viewModel = openViewModel()
        assertEquals(LibraryContent.Loading, viewModel.page.content)

        sync.status.value = SyncStatus(lastOutcome = SyncOutcome.TemporaryFailure(Reason.Offline))
        runCurrent()
        assertEquals(LibraryContent.Failed(canRetry = true), viewModel.page.content)

        viewModel.onEvent(LibraryEvent.Retry)
        runCurrent()
        assertEquals(1, sync.asked)
        assertEquals(LibraryContent.Loading, viewModel.page.content)

        repository.rows.value = listOf(watching)
        sync.finish(SyncOutcome.Done)
        advanceUntilIdle()
        assertEquals(listOf(1), viewModel.page.shownIds)
    }

    @Test
    fun aLaterFailureNeverHidesTheRows() = runViewModelTest {
        repository.rows.value = listOf(watching)
        val viewModel = openViewModel()

        for (failure in listOf(
            SyncOutcome.TemporaryFailure(Reason.NotAnswering),
            SyncOutcome.Rejected(AppError.Unknown()),
            SyncOutcome.TokenRefused,
        )) {
            sync.status.value = SyncStatus(lastOutcome = failure)
            runCurrent()
            assertEquals(listOf(1), viewModel.page.shownIds)
        }
        // Nobody asked for those Syncs, so nobody is told.
        viewModel.test { awaitState() }
    }

    @Test
    fun aRefreshShowsForAsLongAsTheSyncTakes() = runViewModelTest {
        repository.rows.value = listOf(watching)
        val viewModel = openViewModel()

        viewModel.onEvent(LibraryEvent.Refresh)
        viewModel.onEvent(LibraryEvent.Refresh)
        // As long as AniList asks the app to wait.
        advanceTimeBy(1.minutes)
        assertEquals(true, viewModel.page.refreshing)
        assertEquals(1, sync.asked)

        sync.finish(SyncOutcome.Done)
        advanceUntilIdle()
        assertEquals(false, viewModel.page.refreshing)
        viewModel.test { awaitState() }
    }

    @Test
    fun aRefreshThatFailsSaysWhy() = runViewModelTest {
        repository.rows.value = listOf(watching)
        val viewModel = openViewModel()

        for ((outcome, failure) in listOf(
            SyncOutcome.TemporaryFailure(Reason.Offline) to LoadFailure.Offline,
            SyncOutcome.TemporaryFailure(Reason.NotAnswering) to LoadFailure.NotAnswering,
            SyncOutcome.Rejected(AppError.Unknown()) to LoadFailure.Other,
        )) {
            viewModel.onEvent(LibraryEvent.Refresh)
            runCurrent()
            sync.finish(outcome)
            advanceUntilIdle()

            assertEquals(false, viewModel.page.refreshing)
            assertEquals(listOf(1), viewModel.page.shownIds)
            viewModel.test {
                awaitState()
                assertEquals(LibrarySideEffect.SyncFailed(failure), awaitSideEffect())
            }
        }
    }

    @Test
    fun aLapsedSessionKeepsTheRowsUnderTheBanner() = runViewModelTest {
        repository.rows.value = listOf(watching)
        val viewModel = openViewModel()

        session.state.value = SessionState.Lapsed(viewerId = 7)
        runCurrent()
        assertEquals(true, viewModel.page.lapsed)
        assertEquals(listOf(1), viewModel.page.shownIds)

        // No Sync runs, so the refresh just ends.
        viewModel.onEvent(LibraryEvent.Refresh)
        runCurrent()
        sync.finish(null)
        advanceUntilIdle()
        assertEquals(false, viewModel.page.refreshing)
        viewModel.test { awaitState() }
    }

    @Test
    fun aSessionThatLapsedBeforeTheFirstSyncHasNothingToRetry() = runViewModelTest {
        session.state.value = SessionState.Lapsed(viewerId = 7)

        assertEquals(LibraryContent.Failed(canRetry = false), openViewModel().page.content)
    }

    @Test
    fun itFollowsTheListLayout() = runViewModelTest {
        repository.rows.value = listOf(watching)
        val viewModel = openViewModel()
        assertEquals(ListLayout.Standard, viewModel.page.layout)

        deviceSettings.listLayout.value = ListLayout.Compact
        runCurrent()
        assertEquals(ListLayout.Compact, viewModel.page.layout)
    }

    @Test
    fun theCountdownsFollowTheClock() = runViewModelTest {
        val viewModel = openViewModel()
        assertEquals(TestStart, viewModel.page.now)

        advanceTimeBy(1.minutes)
        viewModel.onEvent(LibraryEvent.MinutePassed)

        assertEquals(TestStart + 1.minutes, viewModel.page.now)
    }

    @Test
    fun aTitleOpens() = runViewModelTest {
        val viewModel = openViewModel()

        viewModel.onEvent(LibraryEvent.TitleClicked(mediaId = 1))

        viewModel.test {
            awaitState()
            assertEquals(LibrarySideEffect.OpenMedia(mediaId = 1), awaitSideEffect())
        }
    }

    private fun TestScope.openViewModel(): LibraryViewModel =
        LibraryViewModel(session, repository, settings, deviceSettings, sync, testClock()).also { runCurrent() }

    private val LibraryViewModel.page get() = assertIs<LibraryState.Viewer>(state.value)

    private val LibraryState.Viewer.loaded get() = assertIs<LibraryContent.Loaded>(content)

    private val LibraryState.Viewer.shownIds get() = loaded.items.map { it.media.id }
}
