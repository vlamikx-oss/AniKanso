// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.discover.domain.LibraryStatuses
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.added_to_planning
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.api.SetAside
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryEntryActions
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryEntryActions.Removal
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Viewer's Library on the screens of Discover. */
@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class DiscoverLibraryTest {

    private val repository = FakeDiscoverRepository()
    private val settings = FakeDeviceSettings()
    private val actions = FakeLibraryEntryActions()
    private val outbox = FakeLibraryOutbox()
    private val session = FakeSession()
    private val posted = mutableListOf<AppMessage>()

    @Test
    fun aViewerAndALapsedOneHaveTheirStatusesAndAGuestNone() = runViewModelTest {
        repository.libraryStatuses.value = LibraryStatuses(mapOf(1 to MediaListStatus.CURRENT), isFetched = true)

        library().shown.test {
            assertEquals(null, awaitItem())

            session.state.value = SessionState.LoggedIn(viewerId = 7)
            assertEquals(ViewerLibrary(persistentMapOf(1 to MediaListStatus.CURRENT)), awaitItem())

            session.state.value = SessionState.Lapsed(viewerId = 7)
            repository.libraryStatuses.value = LibraryStatuses(mapOf(1 to MediaListStatus.COMPLETED), isFetched = true)
            assertEquals(ViewerLibrary(persistentMapOf(1 to MediaListStatus.COMPLETED)), awaitItem())

            session.state.value = SessionState.Guest
            assertEquals(null, awaitItem())
        }
    }

    @Test
    fun aTitleIsAddedAsPlanningAndCanBeTakenOutAgain() = runViewModelTest {
        library().addToPlanning(mediaId = 1, title = "Title 1")
        runCurrent()

        assertEquals(listOf(1 to MediaListStatus.PLANNING), actions.added)
        assertEquals(MessageText.Plain(Res.string.added_to_planning, listOf("Title 1")), posted.single().text)
        assertEquals(emptyList(), actions.removals)

        posted.single().action?.run()
        runCurrent()
        assertEquals(listOf<Removal>(Removal.Removed(1, undoable = false)), actions.removals)
    }

    /** Then the entry isn't the one that was added, and the Outbox says so itself. */
    @Test
    fun theUndoIsNoLongerOfferedOnceAniListTurnsOutToHaveTheTitle() = runViewModelTest {
        library().addToPlanning(mediaId = 1, title = "Title 1")
        runCurrent()
        val offer = checkNotNull(posted.single().owner)

        outbox.events.emit(alreadyThere(mediaId = 2))
        runCurrent()
        assertEquals(true, offer.isActive)

        outbox.events.emit(alreadyThere(mediaId = 1))
        runCurrent()
        assertEquals(false, offer.isActive)
    }

    private fun alreadyThere(mediaId: Int) =
        OutboxEvent.AlreadyThere(mediaId, MediaTitle("Title", english = null, native = null), object : SetAside {})

    /** Undo would take out an entry that this didn't add. */
    @Test
    fun aTitleThatIsThereByNowIsNotSaidToBeAdded() = runViewModelTest {
        actions.adds = false

        library().addToPlanning(mediaId = 1, title = "Title 1")
        runCurrent()

        assertEquals(emptyList(), posted)
    }

    @Test
    fun everyScreenShowsTheStatusesAndDoesWhatIsPickedInTheMenu() = runViewModelTest {
        session.state.value = SessionState.LoggedIn(viewerId = 7)
        repository.libraryStatuses.value = LibraryStatuses(mapOf(1 to MediaListStatus.PAUSED), isFetched = true)
        val library = library()
        val season = SeasonalChart(Season(MediaSeason.WINTER, 2026))

        val discover = DiscoverViewModel(repository, testClock(), TestTimeZoneProvider, library)
        val chart = ChartViewModel(Chart.TOP_100_ANIME, repository, settings, library)
        val seasonal = SeasonalViewModel(season, repository, settings, testClock(), TestTimeZoneProvider, library)
        val search = SearchViewModel(
            SearchStart(SearchType.ANIME),
            repository,
            settings,
            testClock(),
            TestTimeZoneProvider,
            library,
        )

        check(discover) { it.library }
        check(chart) { it.library }
        check(seasonal) { it.library }
        check(search) { it.library }
    }

    private suspend fun <State : Any> TestScope.check(
        viewModel: ContractViewModel<State, in MediaMenuEvent, *>,
        library: (State) -> ViewerLibrary?,
    ) {
        runCurrent()
        assertEquals(ViewerLibrary(persistentMapOf(1 to MediaListStatus.PAUSED)), library(viewModel.state.value))

        viewModel.onEvent(MediaMenuEvent.EditEntryClicked(mediaId = 1))
        assertEquals(OpenEditEntry(mediaId = 1), viewModel.sideEffects.first())

        val before = actions.added.size
        viewModel.onEvent(MediaMenuEvent.AddToPlanningClicked(mediaId = 2, title = "Title 2"))
        runCurrent()
        assertEquals(listOf(2 to MediaListStatus.PLANNING), actions.added.drop(before))
    }

    private fun TestScope.library() = libraryOf(repository, session, actions, outbox) { posted += it }
}
