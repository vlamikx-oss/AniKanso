// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.common.SyncStatus
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.FakeSync
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.domain.LibraryFilters
import dev.vlamikx.anikanso.feature.library.domain.LibraryRow
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.vlamikx.anikanso.feature.library.domain.LibrarySelection
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryEntryActions
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The search over the Library. */
@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class LibrarySearchViewModelTest {

    private val session = FakeSession(SessionState.LoggedIn(viewerId = 7))
    private val repository = FakeLibraryRepository()
    private val sync = FakeSync()
    private val actions = FakeLibraryEntryActions()
    private val posted = mutableListOf<AppMessage>()
    private var removal: EntryRemoval? = null

    private val watching = libraryRow(id = 1, MediaListStatus.CURRENT).withGenres("Drama")
    private val planned = libraryRow(id = 12, MediaListStatus.PLANNING).withGenres("Action", "Drama")
    private val dropped = libraryRow(id = 3, MediaListStatus.DROPPED)
    private val manga = libraryRow(id = 14, MediaListStatus.COMPLETED, MediaType.MANGA).withGenres("Horror")

    @Test
    fun theOpenSearchKeepsTheTabsUntilThereIsSomethingToFind() = runViewModelTest {
        val viewModel = openLibrary()
        assertNull(viewModel.page.search)

        viewModel.send(LibrarySearchEvent.Opened)

        val expected = LibrarySearchState(TestStart, newestYear = 2027, genres = persistentListOf("Action", "Drama"))
        assertEquals(expected, viewModel.page.search)
        assertIs<LibraryContent.Loaded>(viewModel.page.content)

        // Spaces alone are nothing.
        viewModel.type("  ")
        assertIs<LibraryContent.Loaded>(viewModel.page.content)
    }

    @Test
    fun itFindsEveryStatusOnceTheTypingStopsForAMoment() = runViewModelTest {
        val viewModel = openLibrary()
        viewModel.send(LibrarySearchEvent.Opened)

        viewModel.send(LibrarySearchEvent.TextChanged("Title"))
        advanceTimeBy(100.milliseconds)
        viewModel.send(LibrarySearchEvent.TextChanged("Title  1 "))
        advanceTimeBy(149.milliseconds)
        runCurrent()
        assertIs<LibraryContent.Loaded>(viewModel.page.content)

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertEquals(LibrarySearch("Title 1"), viewModel.found.search)
        assertEquals(listOf(1, 12), viewModel.foundIds)
        assertEquals(listOf(true, true), viewModel.found.items.map { it.showStatus })
    }

    @Test
    fun theFiltersNarrowItAtOnceAndFindSomethingAlone() = runViewModelTest {
        val viewModel = openLibrary()
        viewModel.send(LibrarySearchEvent.Opened)

        val filters = LibraryFilters(genres = setOf("Drama"))
        viewModel.send(LibrarySearchEvent.FiltersPicked(filters))
        assertEquals(filters, viewModel.page.search?.filters)
        assertEquals(listOf(1, 12), viewModel.foundIds)

        viewModel.type("12")
        assertEquals(LibrarySearch("12", filters), viewModel.found.search)
        assertEquals(listOf(12), viewModel.foundIds)
    }

    @Test
    fun clearingForgetsTheQueryAndTheFiltersAtOnceAndStaysInTheSearch() = runViewModelTest {
        val viewModel = openLibrary()
        viewModel.send(LibrarySearchEvent.Opened)
        viewModel.send(LibrarySearchEvent.FiltersPicked(LibraryFilters(genres = setOf("Drama"))))
        viewModel.type("nothing")
        assertEquals(emptyList<Int>(), viewModel.foundIds)

        viewModel.send(LibrarySearchEvent.Cleared)

        assertEquals(LibraryFilters(), viewModel.page.search?.filters)
        assertIs<LibraryContent.Loaded>(viewModel.page.content)
    }

    @Test
    fun anEmptiedFieldBringsTheTabsBackAtOnce() = runViewModelTest {
        val viewModel = openLibrary()
        viewModel.send(LibrarySearchEvent.Opened)
        viewModel.type("12")

        viewModel.send(LibrarySearchEvent.TextChanged(""))

        assertIs<LibraryContent.Loaded>(viewModel.page.content)
    }

    @Test
    fun nothingIsKeptOnceItCloses() = runViewModelTest {
        val viewModel = openLibrary()
        viewModel.send(LibrarySearchEvent.Opened)
        viewModel.send(LibrarySearchEvent.FiltersPicked(LibraryFilters(genres = setOf("Drama"))))
        // It closes before this is searched for.
        viewModel.send(LibrarySearchEvent.TextChanged("12"))
        viewModel.send(LibrarySearchEvent.Closed)
        advanceTimeBy(1_000.milliseconds)
        assertNull(viewModel.page.search)
        assertIs<LibraryContent.Loaded>(viewModel.page.content)

        viewModel.send(LibrarySearchEvent.Opened)

        // Another search, for a field that starts empty.
        assertEquals(TestStart + 1.seconds, viewModel.page.search?.openedAt)
        assertEquals(LibraryFilters(), viewModel.page.search?.filters)
        assertIs<LibraryContent.Loaded>(viewModel.page.content)
    }

    @Test
    fun loggingOutClosesIt() = runViewModelTest {
        val viewModel = openLibrary()
        viewModel.send(LibrarySearchEvent.Opened)

        session.state.value = SessionState.Guest
        runCurrent()
        session.state.value = SessionState.LoggedIn(viewerId = 8)
        runCurrent()

        assertNull(viewModel.page.search)
    }

    @Test
    fun itSearchesTheOpenTypeInTheCurrentSort() = runViewModelTest {
        repository.rows.value = listOf(watching, planned.copy(scoreRaw = 90), manga)
        val viewModel = openViewModel()
        viewModel.send(LibraryEvent.SortPicked(LibrarySortKey.SCORE))
        viewModel.send(LibrarySearchEvent.Opened)
        viewModel.type("Title 1")
        assertEquals(LibrarySort(LibrarySortKey.SCORE), viewModel.page.sort)
        assertEquals(listOf(12, 1), viewModel.foundIds)

        viewModel.send(LibrarySearchEvent.Closed)
        viewModel.send(LibraryEvent.TypePicked(MediaType.MANGA))
        viewModel.send(LibrarySearchEvent.Opened)
        assertEquals(persistentListOf("Horror"), viewModel.page.search?.genres)
        viewModel.type("Title 1")
        assertEquals(listOf(14), viewModel.foundIds)
    }

    @Test
    fun whatItFoundHoldsStillUntilASyncFinishes() = runViewModelTest {
        val viewModel = openLibrary()
        viewModel.send(LibrarySearchEvent.Opened)
        viewModel.send(
            LibrarySearchEvent.FiltersPicked(LibraryFilters(statuses = setOf(MediaListStatus.CURRENT))),
        )
        assertEquals(listOf(1), viewModel.foundIds)

        repository.rows.value =
            listOf(planned.copy(status = MediaListStatus.CURRENT), watching.copy(status = MediaListStatus.COMPLETED))
        runCurrent()
        assertEquals(listOf(1 to MediaListStatus.COMPLETED), viewModel.found.items.map { it.media.id to it.status })

        sync.status.value = SyncStatus(lastOutcome = SyncOutcome.Done, lastFinishedAt = TestStart)
        runCurrent()
        assertEquals(listOf(12), viewModel.foundIds)
    }

    @Test
    fun undoingARemovalBringsTheRowBackAmongWhatItFound() = runViewModelTest {
        val viewModel = openLibrary()
        viewModel.send(LibrarySearchEvent.Opened)
        viewModel.type("1")
        val found = viewModel.foundIds
        assertTrue(1 in found && found.size > 1)

        removal().remove(mediaId = 1, title = "Title 1")
        repository.rows.value = listOf(planned, dropped, manga)
        runCurrent()
        sync.status.value = SyncStatus(lastOutcome = SyncOutcome.Done, lastFinishedAt = TestStart)
        runCurrent()
        assertEquals(found - 1, viewModel.foundIds)

        repository.rows.value = listOf(watching, planned, dropped, manga)
        checkNotNull(posted.single().action).run()
        runCurrent()
        assertEquals(found, viewModel.foundIds)
    }

    @Test
    fun aPlusOneThatCompletesAFindSaysSo() = runViewModelTest {
        actions.result = IncrementResult.Completed(scored = false)
        val viewModel = openLibrary()
        viewModel.send(LibrarySearchEvent.Opened)
        viewModel.type("1")

        viewModel.sideEffects.test {
            viewModel.send(LibraryEvent.PlusOneClicked(1))
            assertEquals(LibrarySideEffect.Completed(mediaId = 1, title = "Title 1", scored = false), awaitItem())
        }
    }

    @Test
    fun beforeTheFirstSyncItSaysWhatTheLibraryDoes() = runViewModelTest {
        val viewModel = openViewModel()
        viewModel.send(LibrarySearchEvent.Opened)
        viewModel.type("Title")
        assertEquals(LibraryContent.Loading, viewModel.page.content)

        sync.status.value = SyncStatus(lastOutcome = SyncOutcome.TemporaryFailure(Reason.Offline))
        runCurrent()
        assertEquals(LibraryContent.Failed(canRetry = true), viewModel.page.content)

        repository.rows.value = listOf(watching)
        runCurrent()
        assertEquals(listOf(1), viewModel.foundIds)
    }

    context(scope: TestScope)
    private fun LibraryViewModel.send(event: LibraryEvent) {
        onEvent(event)
        scope.runCurrent()
    }

    /** Types [text] and waits for the search. */
    context(scope: TestScope)
    private fun LibraryViewModel.type(text: String) {
        send(LibrarySearchEvent.TextChanged(text))
        scope.advanceTimeBy(150.milliseconds)
        scope.runCurrent()
    }

    private fun LibraryRow.withGenres(vararg genres: String) = copy(media = media.copy(genres = genres.toList()))

    private fun TestScope.openLibrary(): LibraryViewModel {
        repository.rows.value = listOf(watching, planned, dropped, manga)
        return openViewModel()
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
            FakeLibrarySettings(LibrarySelection()),
            sync,
            removal(),
            OpenLibrarySearch(repository, testClock(), TestTimeZoneProvider),
        ),
        FakeDeviceSettings(),
        LibraryEdits(actions, FakeLibraryOutbox(), testClock()),
        sync,
        testClock(),
    ).also { runCurrent() }

    private val LibraryViewModel.page get() = assertIs<LibraryState.Viewer>(state.value)

    private val LibraryViewModel.found get() = assertIs<LibraryContent.Found>(page.content)

    private val LibraryViewModel.foundIds get() = found.items.map { it.media.id }
}
