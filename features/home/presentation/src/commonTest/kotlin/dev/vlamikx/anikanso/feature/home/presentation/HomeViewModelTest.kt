// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.common.SyncStatus
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.FakeSync
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.home.domain.HomeSection
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryEntryActions
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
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
class HomeViewModelTest {

    private val session = FakeSession(SessionState.LoggedIn(viewerId = 7))
    private val repository = FakeHomeRepository()
    private val deviceSettings = FakeDeviceSettings()
    private val actions = FakeLibraryEntryActions()
    private val outbox = FakeLibraryOutbox()
    private val sync = FakeSync()

    @Test
    fun aGuestSeesTheLoginCardUntilTheyLogInAndAfterTheyLogOut() = runViewModelTest {
        session.state.value = SessionState.Guest
        val viewModel = openViewModel()
        assertEquals(HomeState.Guest, viewModel.state.value)

        session.state.value = SessionState.LoggedIn(viewerId = 7)
        runCurrent()
        assertEquals(HomeContent.Loading, viewModel.page.content)

        session.state.value = SessionState.Guest
        runCurrent()
        assertEquals(HomeState.Guest, viewModel.state.value)
        // Nor does a refresh that a Guest can't ask for bring the page back.
        viewModel.onEvent(HomeEvent.MinutePassed)
        runCurrent()
        assertEquals(HomeState.Guest, viewModel.state.value)
    }

    @Test
    fun theButtonsAndTheRowsOpenWhatTheyOffer() = runViewModelTest {
        val viewModel = openViewModel()

        viewModel.test {
            awaitState()
            for ((event, sideEffect) in listOf(
                HomeEvent.LogInClicked to HomeSideEffect.OpenLogin,
                HomeEvent.BrowseDiscoverClicked to HomeSideEffect.OpenDiscover,
                HomeEvent.TitleClicked(mediaId = 1) to HomeSideEffect.OpenMedia(mediaId = 1),
                HomeEvent.EditClicked(mediaId = 1) to HomeSideEffect.OpenEditEntry(mediaId = 1),
            )) {
                viewModel.onEvent(event)
                assertEquals(sideEffect, awaitSideEffect())
            }
        }
    }

    @Test
    fun aRowIsInTheViewersOptionsAndTheirLayout() = runViewModelTest {
        val entry = homeEntry(id = 1).copy(airedEpisodes = 5)
        repository.entries.value = listOf(entry)
        val viewModel = openViewModel()

        val expected = LibraryItem(
            media = entry.media,
            status = MediaListStatus.CURRENT,
            progress = 3,
            scoreRaw = 60,
            scoreFormat = ScoreFormat.POINT_5,
            titleLanguage = TitleLanguage.ENGLISH,
            airedEpisodes = 5,
        )
        assertEquals(listOf(expected), viewModel.page.rows)
        assertEquals(ListLayout.Standard, viewModel.page.layout)

        deviceSettings.listLayout.value = ListLayout.Compact
        runCurrent()
        assertEquals(ListLayout.Compact, viewModel.page.layout)
    }

    @Test
    fun rowsHoldStillWhileTheirContentsChange() = runViewModelTest {
        val viewModel = openWithChangedRows()

        val rows = viewModel.page.rows
        assertEquals(listOf(1, 2, 3), rows.map { it.media.id })
        assertEquals(listOf(4, 12, 12), rows.map { it.progress })
        assertEquals(
            listOf(
                MediaListStatus.CURRENT to false,
                // Caught up, which its marks say.
                MediaListStatus.CURRENT to false,
                MediaListStatus.COMPLETED to true,
            ),
            rows.map { it.status to it.showStatus },
        )
    }

    @Test
    fun anEntryRemovedFromTheLibraryGoesAtOnceAndComesBackInItsPlace() = runViewModelTest {
        val entries = listOf(homeEntry(id = 1), homeEntry(id = 2), homeEntry(id = 3))
        repository.entries.value = entries
        val viewModel = openViewModel()

        repository.entries.value = entries - entries[1]
        runCurrent()
        assertEquals(listOf(1, 3), viewModel.page.shownIds)

        repository.entries.value = entries
        runCurrent()
        assertEquals(listOf(1, 2, 3), viewModel.page.shownIds)
    }

    @Test
    fun theNextVisitAndARefreshReadTheRowsAnew() {
        val visits = mapOf<String, TestScope.(HomeViewModel) -> Unit>(
            "back on screen" to { viewModel ->
                viewModel.onEvent(HomeEvent.Left)
                viewModel.onEvent(HomeEvent.Shown)
            },
            "a refresh" to { viewModel ->
                viewModel.onEvent(HomeEvent.Refresh)
                runCurrent()
                sync.finish(SyncOutcome.Done)
            },
        )
        for ((name, visit) in visits) {
            runViewModelTest {
                val viewModel = openWithChangedRows()

                visit(viewModel)
                runCurrent()

                assertEquals(listOf(4, 1), viewModel.page.shownIds, name)
            }
        }
    }

    @Test
    fun whatIsNoNewVisitLeavesTheRows() = runViewModelTest {
        val viewModel = openWithChangedRows()

        // The device was turned, which starts the screen again without leaving it.
        viewModel.onEvent(HomeEvent.Shown)
        viewModel.onEvent(HomeEvent.MinutePassed)
        runCurrent()
        // An automatic Sync, which nobody here asked for.
        sync.status.value = SyncStatus(running = true)
        runCurrent()
        sync.status.value = SyncStatus(lastOutcome = SyncOutcome.Done, lastFinishedAt = TestStart)
        runCurrent()
        session.state.value = SessionState.Lapsed(viewerId = 7)
        runCurrent()
        session.state.value = SessionState.LoggedIn(viewerId = 7)
        runCurrent()

        assertEquals(listOf(1, 2, 3), viewModel.page.shownIds)
    }

    @Test
    fun whileThereIsNoRowANewOneShowsAtOnce() = runViewModelTest {
        repository.entries.value = emptyList()
        val viewModel = openViewModel()
        assertEquals(HomeContent.Empty, viewModel.page.content)

        repository.entries.value = listOf(homeEntry(id = 1))
        runCurrent()
        assertEquals(listOf(1), viewModel.page.shownIds)

        // The only one is removed, so the page is empty again, and follows the Library again.
        repository.entries.value = emptyList()
        runCurrent()
        assertEquals(HomeContent.Empty, viewModel.page.content)
        repository.entries.value = listOf(homeEntry(id = 2))
        runCurrent()
        assertEquals(listOf(2), viewModel.page.shownIds)
    }

    @Test
    fun aRowKeepsItsSectionUntilTheNextVisit() = runViewModelTest {
        val airing = homeEntry(id = 1).let { it.copy(media = it.media.copy(status = MediaStatus.RELEASING)) }
        repository.entries.value = listOf(airing.copy(airedEpisodes = 4), homeEntry(id = 2))
        val viewModel = openViewModel()
        viewModel.onEvent(HomeEvent.Shown)
        runCurrent()
        val before = mapOf(HomeSection.ContinueWatching to listOf(2), HomeSection.NewEpisodes to listOf(1))
        assertEquals(before, viewModel.page.shownSections)

        repository.entries.value = listOf(airing.copy(airedEpisodes = 4, progress = 4), homeEntry(id = 2))
        runCurrent()
        assertEquals(before, viewModel.page.shownSections)

        viewModel.onEvent(HomeEvent.Left)
        viewModel.onEvent(HomeEvent.Shown)
        runCurrent()
        val after = mapOf(HomeSection.ContinueWatching to listOf(2), HomeSection.Airing to listOf(1))
        assertEquals(after, viewModel.page.shownSections)
    }

    @Test
    fun whileHomeIsOffScreenItsRowsAreAlreadyRightForTheNextVisit() = runViewModelTest {
        val viewModel = openWithChangedRows()

        viewModel.onEvent(HomeEvent.Left)
        runCurrent()
        assertEquals(listOf(4, 1), viewModel.page.shownIds)
        repository.entries.value = listOf(homeEntry(id = 1), homeEntry(id = 5))
        runCurrent()
        assertEquals(listOf(1, 5), viewModel.page.shownIds)

        viewModel.onEvent(HomeEvent.Shown)
        runCurrent()
        // Held again from here on.
        repository.entries.value = listOf(homeEntry(id = 1).copy(progress = 12), homeEntry(id = 5))
        runCurrent()
        assertEquals(listOf(1, 5), viewModel.page.shownIds)
    }

    @Test
    fun aSectionGoesWithItsLastRow() = runViewModelTest {
        val manga = homeEntry(id = 1).let { it.copy(media = it.media.copy(type = MediaType.MANGA)) }
        repository.entries.value = listOf(manga, homeEntry(id = 2))
        val viewModel = openViewModel()

        repository.entries.value = listOf(homeEntry(id = 2))
        runCurrent()

        assertEquals(mapOf(HomeSection.ContinueWatching to listOf(2)), viewModel.page.shownSections)
    }

    @Test
    fun aSectionUnfoldsAndStaysSoOverAVisit() = runViewModelTest {
        repository.entries.value = listOf(homeEntry(id = 1))
        val viewModel = openViewModel()

        viewModel.onEvent(HomeEvent.SectionToggled(HomeSection.ContinueWatching))
        viewModel.onEvent(HomeEvent.Left)
        viewModel.onEvent(HomeEvent.Shown)
        runCurrent()
        assertEquals(setOf(HomeSection.ContinueWatching), viewModel.page.unfolded)

        viewModel.onEvent(HomeEvent.SectionToggled(HomeSection.ContinueWatching))
        runCurrent()
        assertEquals(emptySet(), viewModel.page.unfolded)
    }

    @Test
    fun withNothingToGoOnWithNorToWaitForTheViewerIsCaughtUp() = runViewModelTest {
        repository.entries.value = listOf(homeEntry(id = 1).copy(progress = 12))

        assertEquals(HomeContent.CaughtUp, openViewModel().page.content)
    }

    @Test
    fun plusOneGoesToTheLibraryAndSaysNothingMore() = runViewModelTest {
        repository.entries.value = listOf(homeEntry(id = 1))
        val viewModel = openViewModel()

        for (result in listOf(IncrementResult.Progressed, IncrementResult.Unchanged)) {
            actions.result = result
            viewModel.onEvent(HomeEvent.PlusOneClicked(mediaId = 1))
            runCurrent()
        }

        assertEquals(listOf(1, 1), actions.incremented)
        viewModel.test { awaitState() }
    }

    @Test
    fun aPlusOneThatCompletesAnEntrySaysSo() = runViewModelTest {
        repository.entries.value = listOf(homeEntry(id = 1))
        val viewModel = openViewModel()

        viewModel.test {
            awaitState()
            for (scored in listOf(false, true)) {
                actions.result = IncrementResult.Completed(scored)
                viewModel.onEvent(HomeEvent.PlusOneClicked(mediaId = 1))
                assertEquals(HomeSideEffect.Completed(mediaId = 1, title = "Title 1", scored), awaitSideEffect())
            }
        }
    }

    @Test
    fun theFirstSyncShowsPlaceholdersAndThenItsFailureWithRetry() = runViewModelTest {
        val viewModel = openViewModel()
        assertEquals(HomeContent.Loading, viewModel.page.content)
        // Home counts as drawn from here on, whatever the network does.
        assertEquals(true, viewModel.page.read)

        sync.status.value = SyncStatus(lastOutcome = SyncOutcome.TemporaryFailure(Reason.Offline))
        runCurrent()
        assertEquals(HomeContent.Failed(canRetry = true), viewModel.page.content)

        viewModel.onEvent(HomeEvent.Retry)
        runCurrent()
        assertEquals(1, sync.asked)
        assertEquals(HomeContent.Loading, viewModel.page.content)

        repository.entries.value = listOf(homeEntry(id = 1))
        sync.finish(SyncOutcome.Done)
        advanceUntilIdle()
        assertEquals(listOf(1), viewModel.page.shownIds)
    }

    @Test
    fun aLaterFailureNeverHidesTheRows() = runViewModelTest {
        repository.entries.value = listOf(homeEntry(id = 1))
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
    }

    @Test
    fun aRefreshShowsForAsLongAsTheSyncTakes() = runViewModelTest {
        repository.entries.value = listOf(homeEntry(id = 1))
        val viewModel = openViewModel()

        viewModel.onEvent(HomeEvent.Refresh)
        viewModel.onEvent(HomeEvent.Refresh)
        // As long as AniList asks the app to wait.
        advanceTimeBy(1.minutes)
        assertEquals(true, viewModel.page.refreshing)
        assertEquals(1, sync.asked)

        sync.finish(SyncOutcome.TemporaryFailure(Reason.Offline))
        advanceUntilIdle()
        assertEquals(false, viewModel.page.refreshing)
        assertEquals(listOf(1), viewModel.page.shownIds)
        // Whoever runs the Sync says why it failed.
        viewModel.test { awaitState() }
    }

    @Test
    fun aLapsedSessionKeepsTheRowsAndTheirPlusOne() = runViewModelTest {
        repository.entries.value = listOf(homeEntry(id = 1))
        val viewModel = openViewModel()

        session.state.value = SessionState.Lapsed(viewerId = 7)
        viewModel.onEvent(HomeEvent.PlusOneClicked(mediaId = 1))
        runCurrent()

        assertEquals(true, viewModel.page.lapsed)
        assertEquals(listOf(1), viewModel.page.shownIds)
        assertEquals(listOf(1), actions.incremented)
    }

    @Test
    fun aSessionThatLapsedBeforeTheFirstSyncHasNothingToRetry() = runViewModelTest {
        session.state.value = SessionState.Lapsed(viewerId = 7)

        assertEquals(HomeContent.Failed(canRetry = false), openViewModel().page.content)
    }

    @Test
    fun changesShowOnceTheOldestHasWaitedAMinute() = runViewModelTest {
        val viewModel = openViewModel()

        outbox.pending.value = PendingEdits(count = 2, oldestEditedAt = TestStart)
        advanceTimeBy(1.minutes)
        assertEquals(0, viewModel.page.waitingChanges)
        runCurrent()
        assertEquals(2, viewModel.page.waitingChanges)

        outbox.pending.value = null
        runCurrent()
        assertEquals(0, viewModel.page.waitingChanges)
    }

    /**
     * Home on its first visit with the rows 1, 2 and 3. Since they were read the second is Caught up, the third is
     * completed, and another has joined, with the last activity of all.
     */
    private fun TestScope.openWithChangedRows(): HomeViewModel {
        val third = homeEntry(id = 3)
        repository.entries.value = listOf(homeEntry(id = 1), homeEntry(id = 2), third)
        val viewModel = openViewModel()
        viewModel.onEvent(HomeEvent.Shown)
        runCurrent()
        assertEquals(listOf(1, 2, 3), viewModel.page.shownIds)

        repository.entries.value = listOf(
            homeEntry(id = 4).copy(editedAt = TestStart),
            third.copy(status = MediaListStatus.COMPLETED, progress = 12, editedAt = TestStart),
            homeEntry(id = 2).copy(progress = 12),
            homeEntry(id = 1).copy(progress = 4),
        )
        runCurrent()
        return viewModel
    }

    private fun TestScope.openViewModel(): HomeViewModel = HomeViewModel(
        session,
        HeldSections(repository),
        deviceSettings,
        HomeEdits(actions, outbox, testClock()),
        sync,
        testClock(),
    ).also { runCurrent() }

    private val HomeViewModel.page get() = assertIs<HomeState.Viewer>(state.value)

    private val HomeState.Viewer.rows get() = assertIs<HomeContent.Loaded>(content).sections.flatMap { it.items }

    private val HomeState.Viewer.shownIds get() = rows.map { it.media.id }

    private val HomeState.Viewer.shownSections
        get() = assertIs<HomeContent.Loaded>(content).sections.associate { shown ->
            shown.section to shown.items.map { it.media.id }
        }
}
