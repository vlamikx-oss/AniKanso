// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.added_title
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_planning
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_watching
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.HeartTaps
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryEntryActions
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import dev.vlamikx.anikanso.feature.media.domain.MediaEntry
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import dev.vlamikx.anikanso.feature.media.domain.MediaTracking
import dev.vlamikx.anikanso.feature.profile.testing.FakeFavourites
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The title in the Library, on its page. */
@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class EntryCardViewModelTest {

    private val session = FakeSession().apply { state.value = SessionState.LoggedIn(viewerId = 7) }
    private val repository = FakeMediaRepository()
    private val actions = FakeLibraryEntryActions()
    private val outbox = FakeLibraryOutbox()
    private val posted = mutableListOf<AppMessage>()

    private val entry = MediaEntry(MediaListStatus.CURRENT, 5, 85, ScoreFormat.POINT_10, airedEpisodes = 6)
    private val inLibrary = EntryContent.InLibrary(
        LibraryItem(
            media = testMedia,
            status = MediaListStatus.CURRENT,
            progress = 5,
            scoreRaw = 85,
            scoreFormat = ScoreFormat.POINT_10,
            titleLanguage = TitleLanguage.ENGLISH,
            airedEpisodes = 6,
        ),
    )

    @Test
    fun theCardFollowsTheEntryWhileTheSessionWorksAndAfterItLapsed() = runViewModelTest {
        val viewModel = opened()
        assertEquals(EntryContent.NotInLibrary, viewModel.entry())

        repository.tracking.value = MediaTracking(entry, isFetched = true)
        runCurrent()
        assertEquals(inLibrary, viewModel.entry())

        session.state.value = SessionState.Lapsed(viewerId = 7)
        repository.tracking.value = MediaTracking(entry.copy(progress = 6), isFetched = true)
        runCurrent()
        assertEquals(EntryContent.InLibrary(inLibrary.item.copy(progress = 6)), viewModel.entry())

        session.state.value = SessionState.Guest
        runCurrent()
        assertEquals(EntryContent.Guest, viewModel.entry())
    }

    /** AniList may have an entry, which adding one would replace. */
    @Test
    fun aTitleIsNotOfferedToBeAddedBeforeTheLibraryIsFetched() = runViewModelTest {
        repository.tracking.value = MediaTracking(entry = null, isFetched = false)

        assertEquals(null, opened().entry())
    }

    @Test
    fun aPlusOneSaysOnlyThatTheLastOneCompletedTheTitle() = runViewModelTest {
        val viewModel = opened()

        viewModel.sideEffects.test {
            for (result in listOf(IncrementResult.Progressed, IncrementResult.Unchanged)) {
                actions.result = result
                viewModel.onEvent(MediaEvent.PlusOneClicked)
                runCurrent()
                expectNoEvents()
            }
            for (scored in listOf(true, false)) {
                actions.result = IncrementResult.Completed(scored)
                viewModel.onEvent(MediaEvent.PlusOneClicked)
                assertEquals(MediaSideEffect.Completed(testMedia.id, "Lantern", scored), awaitItem())
            }
        }
        assertEquals(List(4) { testMedia.id }, actions.incremented)
    }

    /** Back right after the tap. */
    @Test
    fun aPlusOneIsStoredEvenIfThePageClosesFirst() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slow = object : LibraryEntryActions by actions {
            override suspend fun incrementProgress(mediaId: Int): IncrementResult {
                gate.await()
                return actions.incrementProgress(mediaId)
            }
        }
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val library = MediaLibrary(session, repository, slow, outbox, { posted += it }, dispatchers)

        val page = launch { library.plusOne(testMedia.id) }
        runCurrent()
        page.cancel()
        gate.complete(Unit)
        page.join()

        assertEquals(listOf(testMedia.id), actions.incremented)
    }

    @Test
    fun aTitleIsAddedWithAnyStatusAndCanBeTakenOutAgain() = runViewModelTest {
        val viewModel = opened()
        val words = mapOf(
            MediaListStatus.PLANNING to Res.string.entry_status_planning,
            MediaListStatus.CURRENT to Res.string.entry_status_watching,
        )
        for ((status, word) in words) {
            posted.clear()
            viewModel.onEvent(MediaEvent.AddClicked(status))
            runCurrent()

            assertEquals(testMedia.id to status, actions.added.last())
            assertEquals(MessageText.Plain(Res.string.added_title, listOf("Lantern", word)), posted.single().text)
        }
        assertEquals(emptyList(), actions.undoneAdds)

        posted.single().action?.run()
        runCurrent()
        assertEquals(listOf(testMedia.id), actions.undoneAdds)
    }

    /** Undo would take out an entry that this didn't add. */
    @Test
    fun aTitleThatIsThereByNowIsNotSaidToBeAdded() = runViewModelTest {
        actions.adds = false

        opened().onEvent(MediaEvent.AddClicked(MediaListStatus.PLANNING))
        runCurrent()

        assertEquals(emptyList(), posted)
    }

    /** Then the entry isn't the one that was added, and the Outbox says so itself. */
    @Test
    fun theUndoIsNoLongerOfferedOnceAniListTurnsOutToHaveTheTitle() = runViewModelTest {
        opened().onEvent(MediaEvent.AddClicked(MediaListStatus.PLANNING))
        runCurrent()
        val offer = checkNotNull(posted.single().owner)

        outbox.events.emit(alreadyThere(mediaId = 8))
        runCurrent()
        assertEquals(true, offer.isActive)

        outbox.events.emit(alreadyThere(testMedia.id))
        runCurrent()
        assertEquals(false, offer.isActive)
    }

    @Test
    fun aClickOnTheCardOpensTheSheet() = runViewModelTest {
        val viewModel = opened()

        viewModel.onEvent(MediaEvent.EditEntryClicked(testMedia.id))

        assertEquals(MediaSideEffect.OpenEditEntry(testMedia.id), viewModel.sideEffects.first())
    }

    private fun alreadyThere(mediaId: Int) =
        OutboxEvent.AlreadyThere(mediaId, MediaTitle("Title", english = null, native = null), mine = null)

    private fun MediaViewModel.entry(): EntryContent? = (state.value as MediaState.Page).entry

    private suspend fun TestScope.opened(): MediaViewModel {
        repository.page.emit(
            Cached.Content(MediaPage.Shown(testMedia, TitleLanguage.ENGLISH, testTop), refreshing = false),
        )
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        return MediaViewModel(
            testMedia.id,
            repository,
            FakeDeviceSettings(),
            ViewerMedia(
                MediaLibrary(session, repository, actions, outbox, { posted += it }, dispatchers),
                FakeFavourites(),
                HeartTaps({ posted += it }, dispatchers, isLapsed = { false }),
            ),
            testClock(),
            TestTimeZoneProvider,
        ).also {
            // As the screen does.
            backgroundScope.launch { it.state.collect {} }
            runCurrent()
        }
    }
}
