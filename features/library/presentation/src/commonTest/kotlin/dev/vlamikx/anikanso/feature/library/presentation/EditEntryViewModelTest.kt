// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.domain.CustomListChoice
import dev.vlamikx.anikanso.feature.library.domain.EditableTitle
import dev.vlamikx.anikanso.feature.library.domain.EntryChange
import dev.vlamikx.anikanso.feature.library.domain.EntryListing
import dev.vlamikx.anikanso.feature.library.domain.EntryScore
import dev.vlamikx.anikanso.feature.library.domain.ListingChange
import dev.vlamikx.anikanso.feature.library.domain.PartialDate
import dev.vlamikx.anikanso.feature.library.domain.SectionScore
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.removed_title
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryEntryActions
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryEntryActions.Removal
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class EditEntryViewModelTest {

    private val session = FakeSession(SessionState.LoggedIn(viewerId = 7))
    private var repository = FakeEntryRepository()
    private val actions = FakeLibraryEntryActions()
    private val posted = mutableListOf<AppMessage>()

    /** The app's one, which every sheet uses. */
    private var removal: EntryRemoval? = null

    @Test
    fun theNextPickIsGivenTheLastOneToTakeBack() = runViewModelTest {
        val viewModel = openViewModel()
        assertEquals(MediaListStatus.CURRENT, viewModel.title.entry?.status)

        viewModel.onEvent(EditEntryEvent.StatusPicked(MediaListStatus.COMPLETED))
        viewModel.onEvent(EditEntryEvent.StatusPicked(MediaListStatus.PAUSED))
        runCurrent()

        assertEquals(MediaListStatus.PAUSED, viewModel.title.entry?.status)
        assertEquals(listOf(MediaListStatus.COMPLETED, MediaListStatus.PAUSED), repository.picks.map { it.first })
        assertEquals(listOf(null, MediaListStatus.COMPLETED), repository.picks.map { it.second?.after?.status })
    }

    @Test
    fun aPickRightBeforeTheSheetClosesIsKept() = runViewModelTest {
        val viewModel = openViewModel()

        viewModel.onEvent(EditEntryEvent.StatusPicked(MediaListStatus.COMPLETED))
        viewModel.onEvent(EditEntryEvent.StatusPicked(MediaListStatus.DROPPED))
        viewModel.viewModelScope.cancel()
        runCurrent()

        assertEquals(MediaListStatus.DROPPED, repository.title.value?.entry?.status)
    }

    @Test
    fun aScoreIsShownInTheViewersFormatAndPickedInIt() = runViewModelTest {
        val viewModel = openViewModel()
        assertEquals(ScoreState(ScoreFormat.POINT_10, shown = 7.0), viewModel.title.score)

        // What it shows already. The 73 stays, also when something else of the entry changes.
        viewModel.onEvent(EditEntryEvent.ScorePicked(7.0))
        viewModel.onEvent(EditEntryEvent.StatusPicked(MediaListStatus.PAUSED))
        runCurrent()
        assertEquals(73, repository.title.value?.score?.raw)

        viewModel.onEvent(EditEntryEvent.ScorePicked(9.0))
        runCurrent()
        assertEquals(9.0, viewModel.title.score?.shown)
        assertEquals(90, repository.title.value?.score?.raw)

        viewModel.onEvent(EditEntryEvent.ScorePicked(null))
        runCurrent()
        assertEquals(ScoreState(ScoreFormat.POINT_10, shown = null), viewModel.title.score)
    }

    @Test
    fun aSectionsScoreMovesTheEntrys() = runViewModelTest {
        val sections = listOf(SectionScore("Story", 8.5), SectionScore("Audio", 0.0))
        val title = editableTitle().copy(score = EntryScore(raw = 40, ScoreFormat.POINT_10_DECIMAL, sections))
        repository = FakeEntryRepository(title)
        val viewModel = openViewModel()
        assertEquals(sections, viewModel.title.score?.sections?.toList())

        viewModel.onEvent(EditEntryEvent.SectionScorePicked("Audio", 7.0))
        runCurrent()

        assertEquals(7.8, viewModel.title.score?.shown)
        assertEquals(SectionScore("Audio", 7.0), viewModel.title.score?.sections?.last())
    }

    @Test
    fun progressCompletesARewatchAndShowsItAtOnce() = runViewModelTest {
        val rewatch = TrackedEntry.New.copy(status = MediaListStatus.REPEATING, progress = 3, rewatches = 1)
        repository = FakeEntryRepository(editableTitle().copy(entry = rewatch))
        val viewModel = openViewModel()

        viewModel.onEvent(EditEntryEvent.EntryChanged(EntryChange.Progress(12)))
        runCurrent()

        val today = PartialDate(2026, 1, 16)
        assertEquals(
            TrackedEntry(MediaListStatus.COMPLETED, 12, 0, rewatches = 2, startedOn = null, completedOn = today),
            viewModel.title.entry,
        )
        assertEquals(LocalDate(2026, 1, 16), viewModel.title.today)
    }

    @Test
    fun theListsShowInTheirOrderAndFastPicksAddUp() = runViewModelTest {
        val lists = listOf("B", "A", "C").map { CustomListChoice(it, isIn = it == "C") }
        repository = FakeEntryRepository(editableTitle().copy(listing = EntryListing(lists, hidden = false, private = false)))
        val viewModel = openViewModel()
        assertEquals(ListingState(lists.toImmutableList()), viewModel.title.listing)

        viewModel.onEvent(EditEntryEvent.ListingChanged(ListingChange.CustomList("A", isIn = true)))
        viewModel.onEvent(EditEntryEvent.ListingChanged(ListingChange.CustomList("C", isIn = false)))
        viewModel.onEvent(EditEntryEvent.ListingChanged(ListingChange.Private(true)))
        viewModel.viewModelScope.cancel()
        runCurrent()

        val stored = repository.title.value?.listing
        assertEquals(listOf("A"), stored?.customLists?.filter { it.isIn }?.map { it.name })
        assertEquals(true, stored?.private)
    }

    @Test
    fun hidingIsOfferedWithAListOrOnceHiddenAndThenUntilTheSheetCloses() = runViewModelTest {
        assertEquals(ListingState(canHide = false), openViewModel().title.listing)

        val hidden = EntryListing(emptyList(), hidden = true, private = false)
        repository = FakeEntryRepository(editableTitle().copy(listing = hidden))
        val viewModel = openViewModel()
        assertEquals(ListingState(canHide = true, hidden = true), viewModel.title.listing)
        assertEquals(true, viewModel.title.listing?.onlyInSearch)

        // A slip can be taken back.
        viewModel.onEvent(EditEntryEvent.ListingChanged(ListingChange.Hidden(false)))
        runCurrent()
        assertEquals(ListingState(canHide = true, hidden = false), viewModel.title.listing)

        assertEquals(ListingState(canHide = false), openViewModel().title.listing)
    }

    @Test
    fun changesRightBeforeTheSheetClosesAreKeptInTheirOrder() = runViewModelTest {
        val viewModel = openViewModel()
        val changes = listOf(
            EntryChange.Progress(4),
            EntryChange.Progress(5),
            EntryChange.Started(PartialDate(2019, null, null)),
            EntryChange.Completed(null),
        )

        changes.forEach { viewModel.onEvent(EditEntryEvent.EntryChanged(it)) }
        viewModel.viewModelScope.cancel()
        runCurrent()

        assertEquals(changes, repository.changes)
        assertEquals(5, repository.title.value?.entry?.progress)
    }

    @Test
    fun notesAreStoredOnceTypingPausesForASecond() = runViewModelTest {
        val viewModel = openViewModel()

        viewModel.onEvent(EditEntryEvent.NotesTyped("G"))
        advanceTimeBy(900.milliseconds)
        viewModel.onEvent(EditEntryEvent.NotesTyped("Good"))
        advanceTimeBy(999.milliseconds)
        runCurrent()
        assertEquals(emptyList(), repository.written)

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertEquals(listOf("Good"), repository.written)
        assertEquals("Good", viewModel.title.notes)

        // Each pause stores once, and an empty field clears them.
        viewModel.onEvent(EditEntryEvent.NotesTyped(""))
        advanceTimeBy(5.seconds)
        assertEquals(listOf("Good", ""), repository.written)
        assertEquals("", viewModel.title.notes)
    }

    @Test
    fun closingTheSheetStoresTheNotesAtOnceAndOnlyOnce() = runViewModelTest {
        val viewModel = openViewModel()

        viewModel.onEvent(EditEntryEvent.NotesTyped("Goo"))
        viewModel.onEvent(EditEntryEvent.NotesLeft("Good"))
        viewModel.viewModelScope.cancel()
        advanceTimeBy(5.seconds)

        assertEquals(listOf("Good"), repository.written)
    }

    @Test
    fun removingStoresTheNotesFirstSoThatAnUndoBringsThemBack() = runViewModelTest {
        val viewModel = openViewModel()
        repository.onWrite = { assertEquals(emptyList(), actions.removals) }

        viewModel.onEvent(EditEntryEvent.NotesTyped("Good"))
        viewModel.onEvent(EditEntryEvent.RemoveClicked)
        viewModel.onEvent(EditEntryEvent.NotesLeft("Good"))
        runCurrent()

        assertEquals(listOf("Good"), repository.written)
        assertEquals(listOf<Removal>(Removal.Removed(1, undoable = true)), actions.removals)
    }

    @Test
    fun aTitleOutsideTheLibraryIsAddedOnlyOnceAStatusIsPicked() = runViewModelTest {
        repository = FakeEntryRepository(editableTitle(status = null))
        actions.onAdd = { _, status -> repository.title.value = editableTitle(status) }
        val viewModel = openViewModel()
        assertNull(viewModel.title.entry)
        assertEquals(emptyList(), actions.added)

        viewModel.onEvent(EditEntryEvent.AddPicked(MediaListStatus.COMPLETED))
        runCurrent()
        assertEquals(listOf(1 to MediaListStatus.COMPLETED), actions.added)
        assertEquals(MediaListStatus.COMPLETED, viewModel.title.entry?.status)

        // What the add filled in goes too with the next pick.
        viewModel.onEvent(EditEntryEvent.StatusPicked(MediaListStatus.PLANNING))
        runCurrent()
        assertEquals(TrackedEntry.New, repository.picks.single().second?.before)
    }

    @Test
    fun anEntryThatIsRemovedElsewhereCanBeAddedAgain() = runViewModelTest {
        val viewModel = openViewModel()

        repository.title.value = editableTitle(status = null)
        runCurrent()

        assertNull(viewModel.title.entry)
    }

    @Test
    fun removingClosesTheSheetAsItIsAndOffersToUndo() = runViewModelTest {
        val viewModel = openViewModel()

        viewModel.onEvent(EditEntryEvent.RemoveClicked)
        viewModel.onEvent(EditEntryEvent.RemoveClicked)
        repository.title.value = editableTitle(status = null)
        runCurrent()

        assertEquals(MediaListStatus.CURRENT, viewModel.title.entry?.status)
        assertEquals(listOf<Removal>(Removal.Removed(1, undoable = true)), actions.removals)
        assertEquals(MessageText.Plain(Res.string.removed_title, listOf("Title 1")), posted.single().text)
        viewModel.test {
            awaitState()
            assertEquals(EditEntrySideEffect.Close, awaitSideEffect())
        }

        posted.single().action?.run()
        runCurrent()
        assertEquals(Removal.Undone(1), actions.removals.last())
    }

    @Test
    fun theRemovalIsSettledOnceTheMessageGoesButNotByAnOlderOne() = runViewModelTest {
        repeat(2) {
            openViewModel().onEvent(EditEntryEvent.RemoveClicked)
            runCurrent()
        }

        assertEquals(2, posted.size)
        val (older, newer) = posted
        older.onDismiss()
        assertEquals(emptyList(), actions.removals.filterIsInstance<Removal.Settled>())
        newer.onDismiss()
        assertEquals(listOf(Removal.Settled(1)), actions.removals.filterIsInstance<Removal.Settled>())
    }

    @Test
    fun theMessageGoesOnceTheRemovalIsSettledElsewhere() = runViewModelTest {
        openViewModel().onEvent(EditEntryEvent.RemoveClicked)
        runCurrent()
        val owner = checkNotNull(posted.single().owner)
        assertTrue(owner.isActive)

        actions.settleRemove(1)
        runCurrent()
        assertTrue(owner.isCompleted)
    }

    @Test
    fun aTitleTheDeviceDoesNotKnowIsLoadedAndCanBeTriedAgain() = runViewModelTest {
        repository = FakeEntryRepository(title = null)
        val answers = List(2) { CompletableDeferred<Result<EditableTitle>>() }
        repository.loads += answers
        val viewModel = openViewModel()
        assertEquals(EditEntryState.Loading, viewModel.state.value)

        answers[0].complete(Result.failure(AppError.Network()))
        runCurrent()
        assertEquals(EditEntryState.Failed(LoadFailure.Offline), viewModel.state.value)

        // The second click finds it loading already.
        repeat(2) { viewModel.onEvent(EditEntryEvent.RetryClicked) }
        runCurrent()
        assertEquals(EditEntryState.Loading, viewModel.state.value)
        answers[1].complete(Result.success(editableTitle(status = null)))
        runCurrent()
        assertNull(viewModel.title.entry)
    }

    @Test
    fun aGuestGetsTheLoginCardAndTheTitleOnceTheyLogIn() = runViewModelTest {
        session.state.value = SessionState.Guest
        val viewModel = openViewModel()
        assertEquals(EditEntryState.Guest, viewModel.state.value)
        viewModel.onEvent(EditEntryEvent.LogInClicked)
        viewModel.test {
            awaitState()
            assertEquals(EditEntrySideEffect.OpenLogin, awaitSideEffect())
        }

        session.state.value = SessionState.LoggedIn(viewerId = 7)
        runCurrent()
        assertEquals(MediaListStatus.CURRENT, viewModel.title.entry?.status)

        // A lapsed Session still edits.
        session.state.value = SessionState.Lapsed(viewerId = 7)
        viewModel.onEvent(EditEntryEvent.StatusPicked(MediaListStatus.PAUSED))
        runCurrent()
        assertEquals(MediaListStatus.PAUSED, viewModel.title.entry?.status)
    }

    @Test
    fun anAdultTitleIsHiddenAndLeadsToSettings() = runViewModelTest {
        repository = FakeEntryRepository(editableTitle(hidden = true))
        val viewModel = openViewModel()
        assertEquals(EditEntryState.AdultHidden, viewModel.state.value)

        viewModel.onEvent(EditEntryEvent.SettingsClicked)
        viewModel.test {
            awaitState()
            assertEquals(EditEntrySideEffect.OpenSettings, awaitSideEffect())
        }
    }

    private fun TestScope.openViewModel(): EditEntryViewModel {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val removal = removal ?: EntryRemoval(actions, { posted += it }, dispatchers).also { removal = it }
        return EditEntryViewModel(mediaId = 1, session, repository, actions, removal)
            .also { runCurrent() }
    }

    private val EditEntryViewModel.title get() = assertIs<EditEntryState.Title>(state.value)
}
