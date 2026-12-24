// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Call
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What the Outbox sends and what it makes of the answers, on a real database (ADR-0066). */
class LibraryOutboxImplTest {

    private val first = libraryEntry(mediaId = 1, customLists = setOf("First"))
    private val second = libraryEntry(mediaId = 2)

    @Test
    fun itReadsTheEntriesOnceAndSavesEachWithOneRequestTheOldestFirst() = runStepTest {
        fetchAll(first, second)
        actions.incrementProgress(2)
        delay(1.seconds)
        repeat(5) { actions.incrementProgress(1) }
        answerEntriesOf(first, second)
        // AniList also has what was changed elsewhere, in a field that wasn't edited here.
        remote.enqueueSave(Result.success(second.saved { copy(progress = 4, scoreRaw = 40) }))
        remote.enqueueSave(Result.success(first.saved { copy(progress = 8) }))

        assertEquals(FlushOutcome.Done, flush())

        val at = TestStart + 1.seconds
        assertEquals(
            listOf(
                Call.EntriesOf(viewerId = 7, listOf(2, 1), Lane.Later, at),
                Call.Save(ENTRY_IDS + 2, mediaId = 2, mapOf(PendingField.PROGRESS to "4"), Lane.Later, at),
                Call.Save(ENTRY_IDS + 1, mediaId = 1, mapOf(PendingField.PROGRESS to "8"), Lane.Later, at),
            ),
            sent(),
        )
        assertNull(outbox.pending.first())
        assertEquals(second.saved { copy(progress = 4, scoreRaw = 40) }.entry, storedEntry(2))
        assertEquals(first.saved { copy(progress = 8) }.entry, storedEntry(1))
    }

    @Test
    fun nothingIsAskedWhenNothingWaits() = runStepTest {
        fetchAll(first)

        assertEquals(FlushOutcome.Done, flush())

        assertEquals(emptyList(), sent())
    }

    @Test
    fun itReadsFiftyEntriesAtATime() = runStepTest {
        val entries = List(51) { libraryEntry(mediaId = it + 1) }
        fetchAll(*entries.toTypedArray())
        entries.forEach { actions.incrementProgress(it.entry.mediaId) }
        entries.chunked(50).forEach { answerEntriesOf(*it.toTypedArray()) }
        entries.forEach { entry -> remote.enqueueSave(Result.success(entry.saved { copy(progress = 4) })) }

        assertEquals(FlushOutcome.Done, flush())

        assertEquals(listOf(50, 1), sent().filterIsInstance<Call.EntriesOf>().map { it.mediaIds.size })
        assertEquals(51, saves().size)
    }

    @Test
    fun aNewEntryIsSavedByItsMediaAndGetsAniListsId() = runStepTest {
        fetchAll(first)
        add(2)
        answerEntriesOf()
        val added = second.saved { newEntry(2, MediaListStatus.PLANNING).entry.copy(entryId = entryId) }
        remote.enqueueSave(Result.success(added))

        assertEquals(FlushOutcome.Done, flush())

        val save = saves().single()
        assertEquals(null to 2, save.entryId to save.mediaId)
        assertEquals(mapOf(PendingField.STATUS to """"PLANNING""""), save.fields)
        assertEquals(added.entry, storedEntry(2))
    }

    // Edited while the edit is on its way

    @Test
    fun aFieldEditedMeanwhileGoesFromTheValueThatWasSent() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        answerEntriesOf(first)
        remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))
        remote.enqueueEntriesOf(Result.failure(AppError.Network()))

        flushAnd(whileSaving = { edit(1) { copy(progress = 6, notes = "Mine") } })

        assertEquals(
            mapOf(PendingField.PROGRESS to ("4" to "6"), PendingField.NOTES to ("null" to """"Mine"""")),
            pendingEdit(1),
        )
        assertEquals(6 to "Mine", storedEntry(1).run { progress to notes })
    }

    @Test
    fun theSameFlushSendsWhatWasEditedMeanwhile() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        answerEntriesOf(first)
        remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))
        answerEntriesOf(first.saved { copy(progress = 4) })
        remote.enqueueSave(Result.success(first.saved { copy(progress = 5) }))

        assertEquals(FlushOutcome.Done, flushAnd(whileSaving = { actions.incrementProgress(1) }))

        assertEquals(listOf("4", "5"), saves().map { it.fields[PendingField.PROGRESS] })
        assertEquals(5, storedEntry(1).progress)
        assertNull(outbox.pending.first())
    }

    @Test
    fun anEditTakenBackMeanwhileIsSentToo() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        answerEntriesOf(first)
        remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))
        remote.enqueueEntriesOf(Result.failure(AppError.Network()))

        flushAnd(whileSaving = { edit(1) { copy(progress = 3) } })

        assertEquals(mapOf(PendingField.PROGRESS to ("4" to "3")), pendingEdit(1))
        assertEquals(3, storedEntry(1).progress)
    }

    @Test
    fun aRewatchFinishedMeanwhileIsStillCountedByAniListAlone() = runStepTest {
        val watched = first.edited { copy(status = MediaListStatus.COMPLETED, progress = 12, rewatches = 2) }
        fetchAll(watched)
        edit(1) { copy(status = MediaListStatus.REPEATING, progress = 0) }
        answerEntriesOf(watched)
        remote.enqueueSave(
            Result.success(watched.saved { copy(status = MediaListStatus.REPEATING, progress = 0) }),
        )
        remote.enqueueEntriesOf(Result.failure(AppError.Network()))

        flushAnd(
            whileSaving = { edit(1) { copy(status = MediaListStatus.COMPLETED, progress = 12, rewatches = 3) } },
        )

        assertEquals(
            mapOf(
                PendingField.STATUS to (""""REPEATING"""" to """"COMPLETED""""),
                PendingField.PROGRESS to ("0" to "12"),
            ),
            pendingEdit(1),
        )
        assertEquals(3, storedEntry(1).rewatches)
    }

    @Test
    fun aNewEntryDeletedWhileItIsSavedIsDeletedThereToo() = runStepTest {
        fetchAll(first)
        add(2)
        answerEntriesOf()
        remote.enqueueSave(Result.success(second))
        answerEntriesOf(second)
        remote.enqueueDelete(Result.success(Unit))

        assertEquals(FlushOutcome.Done, flushAnd(whileSaving = { pendingEdits.delete(2) }))

        assertEquals(ENTRY_IDS + 2, deletes().single().entryId)
        assertEquals(setOf(1), database.storedIds(MediaType.ANIME))
        assertNull(outbox.pending.first())
    }

    @Test
    fun anEntryAddedBackWhileItIsDeletedIsANewOne() = runStepTest {
        fetchAll(first)
        pendingEdits.delete(1)
        answerEntriesOf(first)
        remote.enqueueDelete(Result.success(Unit))
        remote.enqueueEntriesOf(Result.failure(AppError.Network()))

        flushAnd(whileSaving = { add(1) })

        assertEquals(mapOf(PendingField.STATUS to (null to """"PLANNING"""")), pendingEdit(1))
        assertNull(storedEntry(1).entryId)
    }

    // How a request fails

    @Test
    fun aTemporaryFailureStopsKeepsTheEditsAndLeavesTheEarlierSaves() {
        val failures = mapOf(
            AppError.Network() to FlushOutcome.Offline,
            AppError.NotAnswering() to FlushOutcome.NotAnswering,
            AppError.Http(500) to FlushOutcome.NotAnswering,
        )
        for ((failure, outcome) in failures) {
            runStepTest {
                val third = libraryEntry(mediaId = 3)
                fetchAll(first, second, third)
                (1..3).forEach { actions.incrementProgress(it) }
                answerEntriesOf(first, second, third)
                remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))
                remote.enqueueSave(Result.failure(failure))

                assertEquals(outcome to emptyList(), eventsOf { flush() })

                assertEquals(2, saves().size)
                assertEquals(listOf(2, 3), waitingMedia())
                assertEquals(4, storedEntry(2).progress)
            }
        }
    }

    @Test
    fun aReadThatFailsKeepsEveryEdit() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        remote.enqueueEntriesOf(Result.failure(AppError.Network()))
        assertEquals(FlushOutcome.Offline, flush())

        remote.enqueueEntriesOf(Result.failure(AppError.Http(403)))
        assertEquals(FlushOutcome.SomeLeft, flush())

        assertEquals(1, outbox.pending.first()?.count)
    }

    @Test
    fun aRefusedTokenStopsAndKeepsTheEdits() = runStepTest {
        fetchAll(first, second)
        actions.incrementProgress(1)
        actions.incrementProgress(2)
        answerEntriesOf(first, second)
        remote.enqueueSave(Result.failure(ScriptedLibraryRemoteDataSource.RefusedToken))

        assertEquals(FlushOutcome.NotLoggedIn to emptyList(), eventsOf { flush() })

        assertEquals(1, saves().size)
        assertEquals(2, outbox.pending.first()?.count)
    }

    @Test
    fun aRejectedEditIsDroppedAndTheEntryIsAsAniListHasIt() = runStepTest {
        fetchAll(first, second)
        edit(1) { copy(progress = 9, notes = "Mine") }
        actions.incrementProgress(2)
        val aniLists = first.saved { copy(scoreRaw = 40) }
        answerEntriesOf(aniLists, second)
        remote.enqueueSave(Result.failure(ScriptedLibraryRemoteDataSource.RejectedEdit))
        remote.enqueueSave(Result.success(second.saved { copy(progress = 4) }))

        assertEquals(
            FlushOutcome.Done to listOf<OutboxEvent>(OutboxEvent.Rejected(1, first.media.title)),
            eventsOf { flush() },
        )

        assertEquals(aniLists.entry, storedEntry(1))
        assertNull(outbox.pending.first())
    }

    @Test
    fun aRejectedNewEntryIsGone() = runStepTest {
        fetchAll(first)
        add(2)
        answerEntriesOf()
        remote.enqueueSave(Result.failure(ScriptedLibraryRemoteDataSource.RejectedEdit))

        assertEquals(
            FlushOutcome.Done to listOf<OutboxEvent>(OutboxEvent.Rejected(2, second.media.title)),
            eventsOf { flush() },
        )

        assertEquals(setOf(1), database.storedIds(MediaType.ANIME))
        assertNull(outbox.pending.first())
    }

    @Test
    fun aRejectedEditOfAnEntryTheAppCantReadIsUndone() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        remote.enqueueEntriesOf(Result.success(FoundEntries(emptyList(), mediaIds = setOf(1))))
        remote.enqueueSave(Result.failure(ScriptedLibraryRemoteDataSource.RejectedEdit))

        assertEquals(FlushOutcome.Done, flush())

        assertEquals(first.entry, storedEntry(1))
    }

    @Test
    fun anEntryDeletedElsewhereKeepsItsEditAndTheOthersAreSent() = runStepTest {
        fetchAll(first, second, libraryEntry(mediaId = 3))
        (1..3).forEach { actions.incrementProgress(it) }
        // One is gone when the Outbox looks, and the other just after that.
        answerEntriesOf(second, libraryEntry(mediaId = 3))
        remote.enqueueSave(Result.failure(ScriptedLibraryRemoteDataSource.EntryDeletedElsewhere))
        remote.enqueueSave(Result.success(libraryEntry(mediaId = 3).saved { copy(progress = 4) }))

        assertEquals(FlushOutcome.SomeLeft to emptyList(), eventsOf { flush() })

        assertEquals(listOf(2, 3), saves().map { it.mediaId })
        assertEquals(listOf(1, 2), waitingMedia())
    }

    @Test
    fun aFailureOfOneEditKeepsItAndTheOthersAreSent() = runStepTest {
        fetchAll(first, second)
        actions.incrementProgress(1)
        actions.incrementProgress(2)
        answerEntriesOf(first, second)
        remote.enqueueSave(Result.failure(AppError.Http(403)))
        remote.enqueueSave(Result.success(second.saved { copy(progress = 4) }))

        assertEquals(FlushOutcome.SomeLeft, flush())

        assertEquals(listOf(1), waitingMedia())
    }

    @Test
    fun fiveQuickEditsAreOneSave() = runStepTest {
        fetchAll(first)
        repeat(5) { actions.incrementProgress(1) }
        answerEntriesOf(first)
        remote.enqueueSave(Result.success(first.saved { copy(progress = 8) }))

        assertEquals(FlushOutcome.Done, flush())

        assertEquals("8", saves().single().fields[PendingField.PROGRESS])
    }

    // An answer that never came

    @Test
    fun anEditTakenBackAfterItsAnswerWasLostIsSentToo() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        answerEntriesOf(first)
        remote.enqueueSave(Result.failure(AppError.Network()))
        assertEquals(FlushOutcome.Offline, flush())

        edit(1) { copy(progress = 3) }

        // AniList took it.
        answerEntriesOf(first.saved { copy(progress = 4) })
        remote.enqueueSave(Result.success(first))
        assertEquals(FlushOutcome.Done, flush())
        assertEquals(listOf("4", "3"), saves().map { it.fields[PendingField.PROGRESS] })
        assertNull(outbox.pending.first())
    }

    @Test
    fun aNewEntryDeletedAfterItsAnswerWasLostIsDeletedThereToo() = runStepTest {
        fetchAll(first)
        add(2)
        answerEntriesOf()
        remote.enqueueSave(Result.failure(AppError.Network()))
        assertEquals(FlushOutcome.Offline, flush())

        pendingEdits.delete(2)

        answerEntriesOf(second)
        remote.enqueueDelete(Result.success(Unit))
        assertEquals(FlushOutcome.Done, flush())
        assertEquals(ENTRY_IDS + 2, deletes().single().entryId)
        assertNull(outbox.pending.first())
    }

    // Deletions

    @Test
    fun aDeletionIsSentByTheEntrysId() = runStepTest {
        fetchAll(first)
        pendingEdits.delete(1)
        answerEntriesOf(first)
        remote.enqueueDelete(Result.success(Unit))

        assertEquals(FlushOutcome.Done, flush())

        assertEquals(ENTRY_IDS + 1, deletes().single().entryId)
        assertNull(outbox.pending.first())
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
    }

    @Test
    fun anEntryThatIsGoneAlreadyNeedsNoDeletion() = runStepTest {
        fetchAll(first, second)
        pendingEdits.delete(1)
        pendingEdits.delete(2)
        answerEntriesOf(first)
        remote.enqueueDelete(Result.failure(ScriptedLibraryRemoteDataSource.EntryDeletedElsewhere))

        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { flush() })

        assertEquals(1, deletes().size)
        assertNull(outbox.pending.first())
    }

    @Test
    fun aRejectedDeletionBringsTheEntryBack() = runStepTest {
        fetchAll(first)
        pendingEdits.delete(1)
        answerEntriesOf(first)
        remote.enqueueDelete(Result.failure(ScriptedLibraryRemoteDataSource.RejectedEdit))

        assertEquals(
            FlushOutcome.Done to listOf<OutboxEvent>(OutboxEvent.Rejected(1, first.media.title)),
            eventsOf { flush() },
        )

        assertEquals(first.entry, storedEntry(1))
        assertNull(outbox.pending.first())
    }

    // One flush at a time

    @Test
    fun whoeverAsksDuringAFlushWaitsForThatOne() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        answerEntriesOf(first)
        remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))
        remote.answersAfter = 1.seconds

        val outcomes = coroutineScope { List(3) { async { outbox.flush() } }.awaitAll() }

        assertEquals(List(3) { FlushOutcome.Done }, outcomes)
        assertEquals(1, saves().size)
    }

    @Test
    fun someoneWhoWaitsMovesARunningFlushToTheNowLane() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        remote.answersAfter = 1.minutes
        // The first read never gets its answer.
        answerEntriesOf(first)
        remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))

        val outcomes = coroutineScope {
            val automatic = async { outbox.flush() }
            delay(1.seconds)
            listOf(automatic, async { outbox.flush(someoneWaits = true) }).awaitAll()
        }

        assertEquals(listOf(FlushOutcome.Done, FlushOutcome.Done), outcomes)
        assertEquals(
            listOf(Lane.Later to 0.seconds, Lane.Now to 1.seconds),
            sent().filterIsInstance<Call.EntriesOf>().map { it.lane to it.at - TestStart },
        )
        assertEquals(listOf(Lane.Now), saves().map { it.lane })
    }

    @Test
    fun aFlushGoesOnWhenNobodyWaitsForItAnyMore() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        answerEntriesOf(first)
        remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))
        remote.answersAfter = 1.seconds

        coroutineScope {
            val waiting = launch { outbox.flush() }
            delay(500.milliseconds)
            waiting.cancel()
        }
        delay(2.seconds)

        assertNull(outbox.pending.first())
    }

    @Test
    fun whoeverAsksDuringAFlushThatFailsOfflineGetsAnotherTry() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        remote.answersAfter = 10.seconds
        remote.enqueueEntriesOf(Result.failure(AppError.Network()))
        answerEntriesOf(first)
        remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))

        coroutineScope {
            val hanging = async { outbox.flush() }
            delay(1.seconds)
            // The network is back.
            assertEquals(FlushOutcome.Done, outbox.flush())
            assertEquals(FlushOutcome.Done, hanging.await())
        }

        assertNull(outbox.pending.first())
    }

    // The Session and the Sync

    @Test
    fun anAnswerThatComesAfterALogoutStoresNothing() = runStepTest {
        fetchAll(first)
        actions.incrementProgress(1)
        answerEntriesOf(first)
        remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))

        assertEquals(FlushOutcome.NotLoggedIn, flushAnd(whileSaving = { database.sessionDataDao().wipe() }))

        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
    }

    @Test
    fun aCancelledFlushSendsNothingMore() = runStepTest {
        fetchAll(first, second)
        actions.incrementProgress(1)
        actions.incrementProgress(2)
        remote.answersAfter = 1.seconds
        answerEntriesOf(first, second)
        remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))
        coroutineScope {
            val flush = async { outbox.flush() }
            delay(1.5.seconds)

            outbox.cancelRunning()

            assertEquals(FlushOutcome.NotLoggedIn, flush.await())
        }
        delay(1.minutes)
        assertEquals(1, saves().size)
        assertEquals(setOf(1, 2), waitingMedia().toSet())
    }

    @Test
    fun aSyncThatAskedBeforeTheSaveDoesNotUndoIt() = runStepTest {
        fetchAll(first, second)
        actions.incrementProgress(1)
        pendingEdits.delete(2)
        // The Sync's page is from before both, and arrives after them.
        remote.answersAfter = 10.seconds
        answerPage(second, first)
        coroutineScope {
            val sync = async { step.run(background) }
            delay(1.seconds)
            remote.answersAfter = 1.seconds
            answerEntriesOf(first, second)
            remote.enqueueSave(Result.success(first.saved { copy(progress = 4) }))
            remote.enqueueDelete(Result.success(Unit))
            assertEquals(FlushOutcome.Done, outbox.flush())
            assertTrue(sync.isActive)
        }

        assertEquals(4, storedEntry(1).progress)
        assertEquals(setOf(1), database.storedIds(MediaType.ANIME))
    }

    /** The media with a Pending edit, the one that waits the longest first. */
    private suspend fun StepTest.waitingMedia(): List<Int> =
        database.libraryEditWriteDao().pending().map { it.mediaId }.distinct()

    /** What was sent after the first fetch. */
    private fun StepTest.sent(): List<Call> = remote.calls.filterNot { it is Call.Chunk }

    private fun StepTest.saves(): List<Call.Save> = remote.calls.filterIsInstance<Call.Save>()

    private fun StepTest.deletes(): List<Call.Delete> = remote.calls.filterIsInstance<Call.Delete>()

    private suspend fun StepTest.flush(): FlushOutcome = outbox.flush()

    /** Flushes, and does [whileSaving] while the first save or deletion is on its way. */
    private suspend fun StepTest.flushAnd(whileSaving: suspend () -> Unit): FlushOutcome = coroutineScope {
        remote.answersAfter = 1.seconds
        val flush = async { outbox.flush() }
        delay(1.5.seconds)
        whileSaving()
        flush.await()
    }

    /** What [block] gives, with the Outbox's events meanwhile. */
    private suspend fun <T> StepTest.eventsOf(block: suspend () -> T): Pair<T, List<OutboxEvent>> = coroutineScope {
        val events = mutableListOf<OutboxEvent>()
        val collecting = launch(start = CoroutineStart.UNDISPATCHED) { outbox.events.toList(events) }
        val result = block()
        delay(1.seconds)
        collecting.cancel()
        result to events
    }

    /** This entry as AniList has it after a save. */
    private fun RemoteLibraryEntry.saved(change: LibraryEntryEntity.() -> LibraryEntryEntity) =
        edited { change().copy(updatedAt = TestStart + 5.minutes) }
}
