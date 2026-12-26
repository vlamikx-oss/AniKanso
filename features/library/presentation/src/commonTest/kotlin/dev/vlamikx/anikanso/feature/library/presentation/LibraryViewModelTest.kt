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
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import dev.vlamikx.anikanso.feature.library.domain.LibrarySelection
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.completed_title
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryEntryActions
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class LibraryViewModelTest {

    private val session = FakeSession(SessionState.LoggedIn(viewerId = 7))
    private val repository = FakeLibraryRepository()
    private var settings = FakeLibrarySettings()
    private val deviceSettings = FakeDeviceSettings()
    private val actions = FakeLibraryEntryActions()
    private val outbox = FakeLibraryOutbox()
    private val sync = FakeSync()
    private val posted = mutableListOf<AppMessage>()
    private var removal: EntryRemoval? = null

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
    fun aRefreshThatFailsKeepsTheRows() = runViewModelTest {
        repository.rows.value = listOf(watching)
        val viewModel = openViewModel()

        viewModel.onEvent(LibraryEvent.Refresh)
        runCurrent()
        sync.finish(SyncOutcome.TemporaryFailure(Reason.Offline))
        advanceUntilIdle()

        assertEquals(false, viewModel.page.refreshing)
        assertEquals(listOf(1), viewModel.page.shownIds)
        // Whoever runs the Sync says why it failed.
        viewModel.test { awaitState() }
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
    fun theLayoutPickedHereIsTheOneSettingsShows() = runViewModelTest {
        val viewModel = openViewModel()

        viewModel.onEvent(LibraryEvent.LayoutPicked(ListLayout.Compact))
        runCurrent()

        assertEquals(ListLayout.Compact, deviceSettings.listLayout.value)
        assertEquals(ListLayout.Compact, viewModel.page.layout)
    }

    @Test
    fun theSortIsReversedWhenPickedAgainAndKeptForEveryTabAndType() = runViewModelTest {
        val best = libraryRow(id = 4, MediaListStatus.CURRENT).copy(scoreRaw = 90)
        val bestManga = manga.copy(media = manga.media.copy(id = 6), scoreRaw = 90)
        repository.rows.value = listOf(watching, best, planned, manga, bestManga)
        val viewModel = openViewModel()
        assertEquals(LibrarySort(LibrarySortKey.LAST_UPDATED), viewModel.page.sort)

        viewModel.onEvent(LibraryEvent.SortPicked(LibrarySortKey.SCORE))
        runCurrent()
        assertEquals(LibrarySort(LibrarySortKey.SCORE), viewModel.page.sort)
        assertEquals(listOf(4, 1), viewModel.page.shownIds)

        viewModel.onEvent(LibraryEvent.SortPicked(LibrarySortKey.SCORE))
        runCurrent()
        val reversed = LibrarySort(LibrarySortKey.SCORE, reversed = true)
        assertEquals(reversed, viewModel.page.sort)
        assertEquals(listOf(1, 4), viewModel.page.shownIds)

        viewModel.onEvent(LibraryEvent.TypePicked(MediaType.MANGA))
        runCurrent()
        assertEquals(reversed, viewModel.page.sort)
        assertEquals(listOf(3, 6), viewModel.page.shownIds)
        assertEquals(reversed, settings.selection.value.sort)
        assertEquals(reversed, openViewModel().page.sort)

        // Another one starts in its own direction again.
        viewModel.onEvent(LibraryEvent.SortPicked(LibrarySortKey.TITLE))
        runCurrent()
        assertEquals(LibrarySort(LibrarySortKey.TITLE), viewModel.page.sort)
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

    @Test
    fun plusOneGoesToTheLibrary() = runViewModelTest {
        repository.rows.value = listOf(watching)
        val viewModel = openViewModel()

        viewModel.onEvent(LibraryEvent.PlusOneClicked(mediaId = 1))
        runCurrent()

        assertEquals(listOf(1), actions.incremented)
    }

    @Test
    fun aPlusOneThatCompletesAnEntrySaysSoAndOffersToRateIt() = runViewModelTest {
        repository.rows.value = listOf(watching)
        val viewModel = openViewModel()

        viewModel.test {
            awaitState()
            for (scored in listOf(false, true)) {
                actions.result = IncrementResult.Completed(scored)
                viewModel.onEvent(LibraryEvent.PlusOneClicked(mediaId = 1))
                val completed = assertIs<LibrarySideEffect.Completed>(awaitSideEffect())
                assertEquals(LibrarySideEffect.Completed(mediaId = 1, title = "Title 1", scored), completed)

                var rated = 0
                val message = completed.toMessage(onRate = { rated++ })
                assertEquals(MessageText.Plain(Res.string.completed_title, listOf("Title 1")), message.text)
                message.action?.run()
                assertEquals(if (scored) 0 else 1, rated)
            }
        }
    }

    @Test
    fun editingARowOpensItsSheet() = runViewModelTest {
        val viewModel = openViewModel()

        viewModel.onEvent(LibraryEvent.EditClicked(mediaId = 1))

        viewModel.test {
            awaitState()
            assertEquals(LibrarySideEffect.OpenEditEntry(mediaId = 1), awaitSideEffect())
        }
    }

    @Test
    fun rowsHoldStillWhileTheirContentsChange() = runViewModelTest {
        val second = libraryRow(id = 4, MediaListStatus.CURRENT)
        repository.rows.value = listOf(watching, second, planned)
        val viewModel = openViewModel()

        // The second is now the last updated, the first has left the tab, and another has joined it.
        repository.rows.value =
            listOf(second.copy(progress = 4), planned.copy(status = MediaListStatus.CURRENT), completed)
        runCurrent()

        val items = viewModel.page.loaded.items
        assertEquals(
            listOf(
                Triple(1, MediaListStatus.COMPLETED, true),
                Triple(4, MediaListStatus.CURRENT, false),
            ),
            items.map { Triple(it.media.id, it.status, it.showStatus) },
        )
        assertEquals(4, items.last().progress)

        // One that is no longer in the Library goes at once.
        repository.rows.value = listOf(second)
        runCurrent()
        assertEquals(listOf(4), viewModel.page.shownIds)
    }

    @Test
    fun theTabStaysOpenOnceItsLastRowLeft() = runViewModelTest {
        repository.rows.value = listOf(planned, watching)
        settings = settingsOn(MediaListStatus.CURRENT)
        val viewModel = openViewModel()

        repository.rows.value = listOf(planned, completed)
        runCurrent()

        assertEquals(LibraryTab.Status(MediaListStatus.CURRENT), viewModel.page.loaded.selected)
        assertEquals(listOf(1), viewModel.page.shownIds)
    }

    @Test
    fun aNewVisitReadsTheRowsAnew() {
        val planning = LibraryEvent.TabPicked(LibraryTab.Status(MediaListStatus.PLANNING))
        val watchingTab = LibraryEvent.TabPicked(LibraryTab.Status(MediaListStatus.CURRENT))
        val visits = mapOf<String, TestScope.(LibraryViewModel) -> Unit>(
            "another tab" to { viewModel ->
                viewModel.onEvent(planning)
                runCurrent()
                viewModel.onEvent(watchingTab)
            },
            "the other type" to { viewModel ->
                viewModel.onEvent(LibraryEvent.TypePicked(MediaType.MANGA))
                runCurrent()
                viewModel.onEvent(LibraryEvent.TypePicked(MediaType.ANIME))
            },
            "a pick in the bar" to { viewModel -> viewModel.onEvent(LibraryEvent.Shown(picks = 2)) },
            "another sort" to { viewModel ->
                viewModel.onEvent(LibraryEvent.SortPicked(LibrarySortKey.SCORE))
            },
            "a finished Sync" to { _ ->
                sync.status.value = SyncStatus(lastOutcome = SyncOutcome.Done, lastFinishedAt = TestStart)
            },
        )
        for ((name, visit) in visits) {
            sync.status.value = SyncStatus()
            runViewModelTest {
                val viewModel = openWithAChangedRow()

                visit(viewModel)
                runCurrent()

                assertEquals(listOf(4, 2), viewModel.page.shownIds, name)
            }
        }
    }

    @Test
    fun undoingARemovalBringsTheRowBackEvenAfterTheRowsWereReadAnew() {
        val second = libraryRow(id = 4, MediaListStatus.CURRENT)
        // Whether a Sync finishes before the undo, and the order after it.
        for ((syncs, shown) in listOf(false to listOf(1, 4), true to listOf(4, 1))) {
            sync.status.value = SyncStatus()
            posted.clear()
            removal = null
            runViewModelTest {
                repository.rows.value = listOf(watching, second)
                val viewModel = openViewModel()

                removal().remove(mediaId = 1, title = "Title 1")
                repository.rows.value = listOf(second)
                runCurrent()
                if (syncs) sync.status.value = SyncStatus(lastOutcome = SyncOutcome.Done, lastFinishedAt = TestStart)
                runCurrent()
                assertEquals(listOf(4), viewModel.page.shownIds)

                repository.rows.value = listOf(second, watching)
                checkNotNull(posted.single().action).run()
                runCurrent()
                assertEquals(shown, viewModel.page.shownIds)
            }
        }
    }

    @Test
    fun whatIsNoNewVisitLeavesTheRows() = runViewModelTest {
        val viewModel = openWithAChangedRow()

        // Back from a screen above, the same tab again, a Sync that couldn't finish, and a Session that lapses.
        viewModel.onEvent(LibraryEvent.Shown(picks = 1))
        viewModel.onEvent(LibraryEvent.TabPicked(LibraryTab.Status(MediaListStatus.CURRENT)))
        runCurrent()
        sync.status.value = SyncStatus(running = true)
        runCurrent()
        sync.status.value = SyncStatus(lastOutcome = SyncOutcome.TemporaryFailure(Reason.Offline))
        runCurrent()
        session.state.value = SessionState.Lapsed(viewerId = 7)
        runCurrent()
        session.state.value = SessionState.LoggedIn(viewerId = 7)
        runCurrent()

        assertEquals(listOf(1, 4), viewModel.page.shownIds)
    }

    @Test
    fun pickingTheTabThatIsOpenByDefaultLeavesTheRows() = runViewModelTest {
        repository.rows.value = listOf(watching, planned)
        val viewModel = openViewModel()
        repository.rows.value = listOf(watching, planned.copy(status = MediaListStatus.CURRENT))
        runCurrent()

        viewModel.onEvent(LibraryEvent.TabPicked(LibraryTab.Status(MediaListStatus.CURRENT)))
        runCurrent()

        assertEquals(listOf(1), viewModel.page.shownIds)
    }

    @Test
    fun changesShowOnceTheOldestHasWaitedAMinute() = runViewModelTest {
        val viewModel = openViewModel()

        outbox.pending.value = PendingEdits(count = 1, oldestEditedAt = TestStart)
        advanceTimeBy(30.seconds)
        outbox.pending.value = PendingEdits(count = 2, oldestEditedAt = TestStart)
        advanceTimeBy(30.seconds)
        assertEquals(0, viewModel.page.waitingChanges)

        runCurrent()
        assertEquals(2, viewModel.page.waitingChanges)

        // One more shows at once, and the next ones start over when all of those were sent.
        outbox.pending.value = PendingEdits(count = 3, oldestEditedAt = TestStart)
        runCurrent()
        assertEquals(3, viewModel.page.waitingChanges)
        outbox.pending.value = null
        runCurrent()
        assertEquals(0, viewModel.page.waitingChanges)
    }

    @Test
    fun changesFromBeforeTheAppStartedShowAtOnce() = runViewModelTest {
        outbox.pending.value = PendingEdits(count = 1, oldestEditedAt = TestStart - 5.minutes)

        assertEquals(1, openViewModel().page.waitingChanges)
    }

    @Test
    fun aClockSetBackHidesTheChangesForAMinuteAtMost() = runViewModelTest {
        outbox.pending.value = PendingEdits(count = 1, oldestEditedAt = TestStart + 60.minutes)
        val viewModel = openViewModel()

        advanceTimeBy(1.minutes)
        runCurrent()

        assertEquals(1, viewModel.page.waitingChanges)
    }

    private val completed get() = watching.copy(status = MediaListStatus.COMPLETED)

    private fun settingsOn(status: MediaListStatus) =
        FakeLibrarySettings(LibrarySelection(MediaType.ANIME, mapOf(MediaType.ANIME to LibraryTab.Status(status))))

    /** The Library as picked once in the bar, after its first row was completed and another joined the open tab. */
    private fun TestScope.openWithAChangedRow(): LibraryViewModel {
        val second = libraryRow(id = 4, MediaListStatus.CURRENT)
        val another = libraryRow(id = 5, MediaListStatus.PLANNING)
        settings = settingsOn(MediaListStatus.CURRENT)
        repository.rows.value = listOf(watching, second, planned, another, manga)
        val viewModel = openViewModel()
        viewModel.onEvent(LibraryEvent.Shown(picks = 1))
        runCurrent()
        repository.rows.value =
            listOf(completed, second, planned.copy(status = MediaListStatus.CURRENT), another, manga)
        runCurrent()
        assertEquals(listOf(1, 4), viewModel.page.shownIds)
        return viewModel
    }

    /** The one of this test's scope. */
    private fun TestScope.removal(): EntryRemoval = removal ?: EntryRemoval(
        actions,
        { posted += it },
        TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
    ).also { removal = it }

    private fun TestScope.openViewModel(): LibraryViewModel = LibraryViewModel(
        session,
        OpenLibraryPage(
            repository,
            settings,
            sync,
            removal(),
            OpenLibrarySearch(repository, testClock(), TestTimeZoneProvider),
        ),
        deviceSettings,
        LibraryEdits(actions, outbox, testClock()),
        sync,
        testClock(),
    ).also { runCurrent() }

    private val LibraryViewModel.page get() = assertIs<LibraryState.Viewer>(state.value)

    private val LibraryState.Viewer.loaded get() = assertIs<LibraryContent.Loaded>(content)

    private val LibraryState.Viewer.shownIds get() = loaded.items.map { it.media.id }
}
