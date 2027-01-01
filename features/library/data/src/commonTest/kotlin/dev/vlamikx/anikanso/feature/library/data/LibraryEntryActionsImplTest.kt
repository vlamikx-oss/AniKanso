// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Call
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** +1 on a real database. The rules themselves are tested in `domain`. */
class LibraryEntryActionsImplTest {

    @Test
    fun fiveQuickOnesAllCountInOnePendingEdit() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))

        val results = coroutineScope { List(5) { async { actions.incrementProgress(1) } }.awaitAll() }

        assertEquals(List(5) { IncrementResult.Progressed }, results)
        assertEquals(8, storedEntry(1).progress)
        val edit = database.libraryEditWriteDao().pending().single()
        assertEquals(Triple(PendingField.PROGRESS, "3", "8"), Triple(edit.field, edit.base, edit.value))
    }

    @Test
    fun theLastEpisodeSaysWhetherTheEntryIsScored() = runStepTest {
        val nearlyDone = libraryEntry(mediaId = 1).edited { copy(progress = 11) }
        val unscored = libraryEntry(mediaId = 2).edited { copy(progress = 11, scoreRaw = 0) }
        fetchAll(nearlyDone, unscored)

        assertEquals(IncrementResult.Completed(scored = true), actions.incrementProgress(1))
        assertEquals(IncrementResult.Completed(scored = false), actions.incrementProgress(2))

        val completed = storedEntry(1)
        assertEquals(MediaListStatus.COMPLETED, completed.status)
        // The day in the Viewer's time zone.
        assertEquals(
            listOf<Int?>(2026, 1, 16),
            with(completed) { listOf(completedYear, completedMonth, completedDay) },
        )
        assertEquals(listOf<Int?>(2026, 1, null), with(completed) { listOf(startedYear, startedMonth, startedDay) })
    }

    @Test
    fun nothingChangesWithoutAnEntryOrPastTheLastAiredEpisode() = runStepTest {
        val caughtUp = libraryEntry(mediaId = 1).let {
            it.copy(media = it.media.copy(nextAiringEpisode = AiringEpisode(4, TestStart + 1.hours)))
        }
        fetchAll(caughtUp)

        assertEquals(IncrementResult.Unchanged, actions.incrementProgress(1))
        assertEquals(IncrementResult.Unchanged, actions.incrementProgress(2))
        database.sessionDataDao().wipe()
        assertEquals(IncrementResult.Unchanged, actions.incrementProgress(1))

        assertEquals(emptyList(), database.libraryEditWriteDao().pending())
    }

    @Test
    fun theNextEpisodeCountsFromTheMomentItAirs() = runStepTest {
        val caughtUp = libraryEntry(mediaId = 1).let {
            it.copy(media = it.media.copy(nextAiringEpisode = AiringEpisode(4, TestStart + 1.hours)))
        }
        fetchAll(caughtUp)
        val next = AiringScheduleEntity(mediaId = 1, episode = 4, TestStart + 1.hours)
        database.airingScheduleWriteDao().replace(from = TestStart, keptSince = TestStart, listOf(next))
        assertEquals(IncrementResult.Unchanged, actions.incrementProgress(1))

        delay(1.hours)

        assertEquals(IncrementResult.Progressed, actions.incrementProgress(1))
        assertEquals(IncrementResult.Unchanged, actions.incrementProgress(1))
    }

    @Test
    fun theOutboxCountsEntriesFromTheOldestEdit() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1), libraryEntry(mediaId = 2))

        outbox.pending.test {
            assertNull(awaitItem())

            actions.incrementProgress(1)
            assertEquals(PendingEdits(count = 1, oldestEditedAt = TestStart), awaitItem())

            delay(1.minutes)
            actions.incrementProgress(2)
            assertEquals(PendingEdits(count = 2, TestStart, lastEditedAt = TestStart + 1.minutes), awaitItem())
        }
    }

    // Add

    @Test
    fun addingAppliesTheRulesAndLeavesAnEntryThatIsThereAlone() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))
        val media = libraryEntry(mediaId = 2).media.copy(isAdult = true)
        database.catalogueDao().upsert(media = listOf(media))

        assertTrue(actions.add(2, MediaListStatus.COMPLETED))
        assertFalse(actions.add(2, MediaListStatus.PLANNING))
        assertFalse(actions.add(1, MediaListStatus.PLANNING))
        // The device doesn't know it.
        assertFalse(actions.add(3, MediaListStatus.PLANNING))

        assertEquals(12, storedEntry(2).progress)
        assertEquals(
            setOf(
                PendingField.STATUS,
                PendingField.PROGRESS,
                PendingField.COMPLETED_ON,
            ),
            pendingEdit(2).keys,
        )
        assertEquals(MediaListStatus.CURRENT, storedEntry(1).status)
        assertEquals(emptyMap(), pendingEdit(1))
    }

    @Test
    fun aGuestAddsNothing() = runStepTest {
        database.sessionDataDao().wipe()
        database.catalogueDao().upsert(media = listOf(libraryEntry(mediaId = 2).media))

        assertFalse(actions.add(2, MediaListStatus.PLANNING))
    }

    // Remove

    @Test
    fun aRemovedEntryIsGoneAtOnceAndUndoBringsAllOfItBack() = runStepTest {
        val entry = libraryEntry(mediaId = 1, customLists = setOf("First"))
        fetchAll(entry)
        edit(1) { copy(progress = 7, notes = "Mine") }
        val edits = database.libraryEditWriteDao().pending()

        actions.remove(1, undoable = true)
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
        assertEquals(setOf(PendingField.DELETED), pendingEdit(1).keys)

        actions.undoRemove(1)
        assertEquals(entry.edited { copy(progress = 7, notes = "Mine") }.entry, storedEntry(1))
        assertEquals(listOf("First"), database.libraryEditWriteDao().customLists(1))
        assertEquals(entry.media.genres.toSet(), database.libraryDao().genres(1).toSet())
        assertEquals(entry.synonyms, database.libraryDao().searchRow(1)?.synonyms)
        assertEquals(edits.toSet(), database.libraryEditWriteDao().pending().toSet())
    }

    @Test
    fun undoBringsBackWhatASyncFoundMeanwhile() = runStepTest {
        val entry = libraryEntry(mediaId = 1)
        fetchAll(entry)
        edit(1) { copy(notes = "Mine") }

        actions.remove(1, undoable = true)
        fetchAll(entry.edited { copy(progress = 6) })
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))

        actions.undoRemove(1)
        assertEquals(6, storedEntry(1).progress)
        assertEquals("Mine", storedEntry(1).notes)
        assertEquals(setOf(PendingField.NOTES), pendingEdit(1).keys)
    }

    @Test
    fun anUnsentAddAndARemoveLeaveNothing() = runStepTest {
        add(2)

        actions.remove(2)

        assertEquals(emptyList(), database.libraryEditWriteDao().pending())
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
    }

    @Test
    fun undoDoesNothingOnceTheRemovalIsSettledOrTheEntryIsBackOrTheViewerIsAnother() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1), libraryEntry(mediaId = 2), libraryEntry(mediaId = 3))

        actions.remove(1, undoable = true)
        actions.settleRemove(1)
        actions.undoRemove(1)
        assertEquals(setOf(2, 3), database.storedIds(MediaType.ANIME))

        actions.remove(2, undoable = true)
        actions.add(2, MediaListStatus.PAUSED)
        actions.undoRemove(2)
        assertEquals(MediaListStatus.PAUSED, storedEntry(2).status)

        actions.remove(3, undoable = true)
        database.sessionDataDao().wipe()
        database.viewerWriteDao().replace(viewer(id = 8))
        actions.undoRemove(3)
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
    }

    @Test
    fun aRemovalWaitsForTheOutboxUntilItIsSettled() = runStepTest {
        val entry = libraryEntry(mediaId = 1)
        fetchAll(entry)
        actions.remove(1, undoable = true)

        assertNull(outbox.pending.first())
        assertEquals(FlushOutcome.Done, outbox.flush())
        assertEquals(emptyList(), remote.calls.filterIsInstance<Call.Delete>())

        actions.settleRemove(1)
        assertEquals(1, outbox.pending.first()?.count)
        answerEntriesOf(entry)
        remote.enqueueDelete(Result.success(Unit))
        assertEquals(FlushOutcome.Done, outbox.flush())
        assertEquals(listOf(ENTRY_IDS + 1), remote.calls.filterIsInstance<Call.Delete>().map { it.entryId })
        assertNull(outbox.pending.first())
    }

    @Test
    fun settlingAllRemovalsMakesThemCountAndEndsTheirUndo() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1), libraryEntry(mediaId = 2))
        actions.remove(1, undoable = true)
        actions.remove(2, undoable = true)
        assertEquals(setOf(1, 2), actions.undoable.first())
        assertNull(outbox.pending.first())
        // A login as another Viewer counts what the database has, so these are always among it.
        assertEquals(2, database.libraryDao().pendingEdits().first().count)

        outbox.settleRemovals()
        assertEquals(emptySet(), actions.undoable.first())
        assertEquals(2, outbox.pending.first()?.count)

        actions.undoRemove(1)
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
    }

    @Test
    fun aRemovalThatCantBeUndoneIsSentAtOnce() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))

        actions.remove(1)
        actions.undoRemove(1)

        assertEquals(1, outbox.pending.first()?.count)
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
    }
}
