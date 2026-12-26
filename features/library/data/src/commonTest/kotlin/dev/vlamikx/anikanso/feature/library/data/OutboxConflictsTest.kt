// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Companion.EntryDeletedElsewhere
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Companion.RejectedEdit
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What the Outbox does about changes made on another device, on a real database (ADR-0066). Edits are made at [TestStart]. */
class OutboxConflictsTest {

    private val first = libraryEntry(mediaId = 1)
    private val second = libraryEntry(mediaId = 2)

    // Field by field

    @Test
    fun aFieldChangedHereAloneIsSentAndOneChangedThereAloneIsKept() = runStepTest {
        fetchAll(first)
        edit(1) { copy(progress = 5) }
        val theirs = first.changed(1.minutes) { copy(scoreRaw = 40) }
        answerEntriesOf(theirs)
        val merged = theirs.changed(2.minutes) { copy(progress = 5) }
        remote.enqueueSave(Result.success(merged))

        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })

        assertEquals(mapOf(PendingField.PROGRESS to "5"), saves().single().fields)
        assertEquals(merged.entry, storedEntry(1))
    }

    @Test
    fun aFieldThatAniListAlreadyHasIsDropped() = runStepTest {
        fetchAll(first)
        edit(1) { copy(progress = 5) }
        val theirs = first.changed(1.minutes) { copy(progress = 5, scoreRaw = 40) }
        answerEntriesOf(theirs)

        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })

        assertEquals(emptyList(), saves())
        assertEquals(theirs.entry, storedEntry(1))
        assertNull(outbox.pending.first())
    }

    @Test
    fun theLaterChangeWinsAConflict() {
        // Exactly as late as AniList's is the Viewer's.
        for (theirs in listOf((-1).minutes, Duration.ZERO)) {
            runStepTest {
                fetchAll(first)
                edit(1) { copy(progress = 5) }
                answerEntriesOf(first.changed(theirs) { copy(progress = 7) })
                remote.enqueueSave(Result.success(first.changed(1.minutes) { copy(progress = 5) }))

                assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() }, "$theirs")

                assertEquals(mapOf(PendingField.PROGRESS to "5"), saves().single().fields)
            }
        }
        runStepTest {
            fetchAll(first)
            edit(1) { copy(progress = 5) }
            val theirs = first.changed(1.seconds) { copy(progress = 7) }
            answerEntriesOf(theirs)

            val (outcome, events) = eventsOf { outbox.flush() }

            assertEquals(FlushOutcome.Done, outcome)
            assertEquals(emptyList(), saves())
            assertEquals(theirs.entry, storedEntry(1))
            assertNull(outbox.pending.first())
            assertEquals(listOf(first.media.title), assertIs<OutboxEvent.NewerKept>(events.single()).titles)
        }
    }

    @Test
    fun theEditTimeIsCorrectedByAniListsClock() {
        // The device's clock is an hour behind, so its edit was made later than its time says. And the other way round.
        for ((offset, wins) in listOf(1.hours to true, (-1).hours to false)) {
            runStepTest {
                serverClock.offset = offset
                fetchAll(first)
                edit(1) { copy(progress = 5) }
                val theirs = if (wins) 30.minutes else (-30).minutes
                answerEntriesOf(first.changed(theirs) { copy(progress = 7) })
                if (wins) remote.enqueueSave(Result.success(first.changed(offset) { copy(progress = 5) }))

                val (_, events) = eventsOf { outbox.flush() }

                assertEquals(if (wins) 1 else 0, saves().size, "$offset")
                assertEquals(if (wins) 0 else 1, events.size, "$offset")
            }
        }
    }

    @Test
    fun aConflictOfOneFieldLeavesTheOthersToTheirOwnRules() = runStepTest {
        fetchAll(first)
        edit(1) { copy(progress = 5, notes = "Mine", scoreRaw = 40) }
        val theirs = first.changed(1.minutes) { copy(progress = 7, scoreRaw = 40) }
        answerEntriesOf(theirs)
        val merged = theirs.changed(2.minutes) { copy(notes = "Mine") }
        remote.enqueueSave(Result.success(merged))

        val (_, events) = eventsOf { outbox.flush() }

        assertEquals(mapOf(PendingField.NOTES to """"Mine""""), saves().single().fields)
        assertEquals(1, events.size)
        assertEquals(merged.entry, storedEntry(1))
        assertNull(outbox.pending.first())
    }

    @Test
    fun aRewatchCountThatTheViewerTypedIsSentEvenIfAniListHasIt() = runStepTest {
        val rewatching = first.edited { copy(status = MediaListStatus.REPEATING, rewatches = 2) }
        fetchAll(rewatching)
        // AniList would add one to it.
        edit(1) { copy(status = MediaListStatus.COMPLETED) }
        edit(1) { copy(rewatches = 3) }
        edit(1) { copy(rewatches = 2) }
        answerEntriesOf(rewatching)
        val done = rewatching.changed(1.minutes) { copy(status = MediaListStatus.COMPLETED) }
        remote.enqueueSave(Result.success(done))

        assertEquals(FlushOutcome.Done, outbox.flush())

        assertEquals("2", saves().single().fields[PendingField.REWATCHES])
    }

    // What the Viewer hears of it, and "Use mine"

    @Test
    fun oneFlushTellsOfAllItsConflictsAtOnce() = runStepTest {
        fetchAll(first, second)
        edit(1) { copy(progress = 5) }
        edit(2) { copy(progress = 6) }
        answerEntriesOf(
            first.changed(1.minutes) { copy(progress = 7) },
            second.changed(1.minutes) { copy(progress = 7) },
        )

        val (_, events) = eventsOf { outbox.flush() }

        val event = assertIs<OutboxEvent.NewerKept>(events.single())
        assertEquals(listOf(first.media.title, second.media.title), event.titles)

        outbox.bringBack(event.mine)
        assertEquals(mapOf(PendingField.PROGRESS to ("7" to "5")), pendingEdit(1))
        assertEquals(mapOf(PendingField.PROGRESS to ("7" to "6")), pendingEdit(2))
    }

    @Test
    fun aConflictIsToldEvenWhenTheFlushFailsAfterIt() = runStepTest {
        fetchAll(first, second)
        edit(1) { copy(progress = 5) }
        edit(2) { copy(progress = 6) }
        answerEntriesOf(first.changed(1.minutes) { copy(progress = 7) }, second)
        remote.enqueueSave(Result.failure(AppError.Network()))

        val (outcome, events) = eventsOf { outbox.flush() }

        assertEquals(FlushOutcome.Offline, outcome)
        assertIs<OutboxEvent.NewerKept>(events.single())
    }

    @Test
    fun aConflictWaitsWithTheRestOfAnEditThatCouldNotBeSent() = runStepTest {
        fetchAll(first)
        edit(1) { copy(progress = 5, notes = "Mine") }
        answerEntriesOf(first.changed(1.minutes) { copy(progress = 7) })
        remote.enqueueSave(Result.failure(AppError.Network()))

        assertEquals(FlushOutcome.Offline to emptyList(), eventsOf { outbox.flush() })

        assertEquals(setOf(PendingField.PROGRESS, PendingField.NOTES), pendingEdit(1).keys)
        assertEquals(5, storedEntry(1).progress)
    }

    @Test
    fun useMineWinsTheNextTime() = runStepTest {
        fetchAll(first)
        edit(1) { copy(progress = 5) }
        val theirs = first.changed(1.minutes) { copy(progress = 7) }
        answerEntriesOf(theirs)
        val (_, events) = eventsOf { outbox.flush() }

        outbox.bringBack(assertIs<OutboxEvent.NewerKept>(events.single()).mine)

        assertEquals(5, storedEntry(1).progress)
        answerEntriesOf(theirs)
        remote.enqueueSave(Result.success(first.changed(2.minutes) { copy(progress = 5) }))
        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })
        assertEquals("5", saves().single().fields[PendingField.PROGRESS])
    }

    @Test
    fun useMineLeavesAFieldThatWasEditedSince() = runStepTest {
        fetchAll(first)
        edit(1) { copy(progress = 5, notes = "Mine") }
        answerEntriesOf(first.changed(1.minutes) { copy(progress = 7, notes = "Theirs") })
        val (_, events) = eventsOf { outbox.flush() }
        edit(1) { copy(progress = 8) }

        outbox.bringBack(assertIs<OutboxEvent.NewerKept>(events.single()).mine)

        assertEquals(8 to "Mine", storedEntry(1).run { progress to notes })
    }

    @Test
    fun useMineCountsAFinishedRewatchOnce() = runStepTest {
        val rewatching = first.edited { copy(status = MediaListStatus.REPEATING, rewatches = 2) }
        fetchAll(rewatching.edited { copy(status = MediaListStatus.PAUSED) })
        edit(1) { copy(status = MediaListStatus.COMPLETED) }
        answerEntriesOf(rewatching.changed(1.minutes) { this })
        val (_, events) = eventsOf { outbox.flush() }

        outbox.bringBack(assertIs<OutboxEvent.NewerKept>(events.single()).mine)

        assertEquals(3, storedEntry(1).rewatches)
        assertEquals(setOf(PendingField.STATUS), pendingEdit(1).keys, "AniList counts it")
    }

    // An entry that was removed or added elsewhere

    @Test
    fun anEntryRemovedElsewhereGoesHereToo() = runStepTest {
        fetchAll(first, second)
        edit(1) { copy(progress = 5) }
        edit(2) { copy(progress = 5) }
        // One is gone when the Outbox looks, and the other just after that.
        answerEntriesOf(second)
        remote.enqueueSave(Result.failure(EntryDeletedElsewhere))

        val (outcome, events) = eventsOf { outbox.flush() }

        assertEquals(FlushOutcome.Done, outcome)
        assertEquals(listOf(2), saves().map { it.mediaId })
        assertEquals(listOf(1, 2), events.map { assertIs<OutboxEvent.RemovedElsewhere>(it).mediaId })
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
        assertNull(outbox.pending.first())
    }

    @Test
    fun addBackSavesTheEntryAsTheViewerHadItAsANewOne() = runStepTest {
        fetchAll(first)
        edit(1) { copy(progress = 5) }
        answerEntriesOf()
        val (_, events) = eventsOf { outbox.flush() }

        outbox.bringBack(assertIs<OutboxEvent.RemovedElsewhere>(events.single()).entry)

        assertEquals(5 to null, storedEntry(1).run { progress to entryId })
        assertEquals(setOf(null), pendingEdit(1).values.map { it.first }.toSet(), "there is no base")
        answerEntriesOf()
        remote.enqueueSave(Result.success(first.changed(1.minutes) { copy(entryId = 9, progress = 5) }))
        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })
        val save = saves().single()
        assertEquals(null to 1, save.entryId to save.mediaId)
        assertEquals("85" to "5", save.fields.run { get(PendingField.SCORE_RAW) to get(PendingField.PROGRESS) })
        assertEquals(9, storedEntry(1).entryId)
    }

    @Test
    fun anEntryAddedOnBothSidesIsComparedWithNoEntry() = runStepTest {
        fetchAll(first)
        add(2, MediaListStatus.CURRENT)
        edit(2) { copy(scoreRaw = 90) }
        // Someone planned it on another device later. No score there is nobody's choice, so the Viewer's isn't a Conflict.
        val theirs = second.changed(1.minutes) { newEntry(2, MediaListStatus.PLANNING).entry.copy(entryId = entryId) }
        answerEntriesOf(first, theirs)
        val merged = theirs.changed(2.minutes) { copy(scoreRaw = 90) }
        remote.enqueueSave(Result.success(merged))

        val (_, events) = eventsOf { outbox.flush() }

        val save = saves().single()
        assertEquals(ENTRY_IDS + 2, save.entryId)
        assertEquals(mapOf(PendingField.SCORE_RAW to "90"), save.fields)
        assertIs<OutboxEvent.AlreadyThere>(events.single())
        assertEquals(merged.entry, storedEntry(2))
    }

    @Test
    fun aNewEntryThatAniListFindsNoMediaForIsRejected() = runStepTest {
        fetchAll(first)
        add(2)
        answerEntriesOf()
        remote.enqueueSave(Result.failure(EntryDeletedElsewhere))

        assertIs<OutboxEvent.Rejected>(eventsOf { outbox.flush() }.second.single())
    }

    // Deletions

    @Test
    fun aDeletionLosesToALaterChangeAndRemoveAnywayDeletesIt() = runStepTest {
        fetchAll(first)
        pendingEdits.delete(1)
        val theirs = first.changed(1.minutes) { copy(progress = 7) }
        answerEntriesOf(theirs)

        val (outcome, events) = eventsOf { outbox.flush() }

        assertEquals(FlushOutcome.Done, outcome)
        assertEquals(emptyList(), deletes())
        assertEquals(theirs.entry, storedEntry(1))
        assertNull(outbox.pending.first())

        delay(2.minutes)
        outbox.bringBack(assertIs<OutboxEvent.DeletionLost>(events.single()).deletion)
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
        answerEntriesOf(theirs)
        remote.enqueueDelete(Result.success(Unit))
        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })
        assertEquals(ENTRY_IDS + 1, deletes().single().entryId)
    }

    @Test
    fun removeAnywayWinsAtOnceOverTheChangeThatItSaw() = runStepTest {
        fetchAll(first)
        pendingEdits.delete(1)
        // By a clock that is ahead of what this device knows of it.
        val theirs = first.changed(1.hours) { copy(progress = 7) }
        answerEntriesOf(theirs)
        val (_, events) = eventsOf { outbox.flush() }

        outbox.bringBack(assertIs<OutboxEvent.DeletionLost>(events.single()).deletion)

        answerEntriesOf(theirs)
        remote.enqueueDelete(Result.success(Unit))
        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })
    }

    @Test
    fun aDeletionWinsOverAnEarlierChange() = runStepTest {
        fetchAll(first)
        delay(2.minutes)
        pendingEdits.delete(1)
        answerEntriesOf(first.changed(1.minutes) { copy(progress = 7) })
        remote.enqueueDelete(Result.success(Unit))

        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })

        assertEquals(1, deletes().size)
    }

    @Test
    fun aDeletionMadeWhileTheEntryIsSavedIsNotTakenForALostOne() = runStepTest {
        fetchAll(first)
        edit(1) { copy(progress = 5) }
        answerEntriesOf(first)
        // AniList writes the save after the deletion was made here.
        val saved = first.changed(10.seconds) { copy(progress = 5) }
        remote.enqueueSave(Result.success(saved))
        answerEntriesOf(saved)
        remote.enqueueDelete(Result.success(Unit))
        remote.answersAfter = 10.seconds

        val (outcome, events) = eventsOf {
            coroutineScope {
                val flush = async { outbox.flush() }
                delay(15.seconds)
                pendingEdits.delete(1)
                flush.await()
            }
        }

        assertEquals(FlushOutcome.Done to emptyList(), outcome to events)
        assertEquals(1, deletes().size)
    }

    @Test
    fun aSaveWhoseAnswerWasLostIsNoChangeMadeElsewhere() {
        for (deletes in listOf(false, true)) {
            runStepTest {
                fetchAll(first)
                edit(1) { copy(progress = 5) }
                answerEntriesOf(first)
                remote.enqueueSave(Result.failure(AppError.Network()))
                assertEquals(FlushOutcome.Offline, outbox.flush())
                if (deletes) pendingEdits.delete(1) else edit(1) { copy(progress = 6) }

                // AniList took it, and by its clock that was after the second edit.
                answerEntriesOf(first.changed(1.minutes) { copy(progress = 5) })
                remote.enqueueDelete(Result.success(Unit))
                remote.enqueueSave(Result.success(first.changed(2.minutes) { copy(progress = 6) }))

                assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() }, "$deletes")
                assertEquals(if (deletes) 1 else 0, deletes().size)
                val sent = if (deletes) listOf("5") else listOf("5", "6")
                assertEquals(sent, saves().map { it.fields[PendingField.PROGRESS] })
            }
        }
    }

    @Test
    fun theTimeOfADeletionIsCorrectedByAniListsClock() {
        for ((offset, wins) in listOf(1.hours to true, (-1).hours to false)) {
            runStepTest {
                serverClock.offset = offset
                fetchAll(first)
                pendingEdits.delete(1)
                answerEntriesOf(first.changed(if (wins) 30.minutes else (-30).minutes) { copy(progress = 7) })
                if (wins) remote.enqueueDelete(Result.success(Unit))

                val (_, events) = eventsOf { outbox.flush() }

                assertEquals(if (wins) 1 else 0, deletes().size, "$offset")
                assertEquals(if (wins) 0 else 1, events.size, "$offset")
            }
        }
    }

    // Around it

    @Test
    fun aFullFetchLeavesAnEntryRemovedElsewhereToTheFlush() = runStepTest {
        fetchAll(first, second)
        edit(1) { copy(progress = 5) }
        answerChunk(second)
        answerChunk()
        answerEntriesOf()

        assertEquals(SyncOutcome.Done, step.run(person))

        assertEquals(5, storedEntry(1).progress)
        answerEntriesOf()
        assertIs<OutboxEvent.RemovedElsewhere>(eventsOf { outbox.flush() }.second.single())
    }

    @Test
    fun aRejectedEditIsToldOnce() = runStepTest {
        fetchAll(first)
        edit(1) { copy(progress = 5, notes = "Mine") }
        val theirs = first.changed(1.minutes) { copy(progress = 7) }
        answerEntriesOf(theirs)
        remote.enqueueSave(Result.failure(RejectedEdit))

        assertIs<OutboxEvent.Rejected>(eventsOf { outbox.flush() }.second.single())
        assertEquals(theirs.entry, storedEntry(1))
    }

    @Test
    fun nothingIsBroughtBackForAnotherViewer() = runStepTest {
        fetchAll(first)
        edit(1) { copy(progress = 5) }
        answerEntriesOf()
        val (_, events) = eventsOf { outbox.flush() }
        database.sessionDataDao().wipe()
        database.viewerWriteDao().replace(viewer(id = 8))

        outbox.bringBack(assertIs<OutboxEvent.RemovedElsewhere>(events.single()).entry)

        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
    }

    private fun StepTest.saves(): List<Call.Save> = remote.calls.filterIsInstance<Call.Save>()

    private fun StepTest.deletes(): List<Call.Delete> = remote.calls.filterIsInstance<Call.Delete>()

    /** This entry as it is on AniList after a change made [after] the test's start. */
    private fun RemoteLibraryEntry.changed(after: Duration, change: LibraryEntryEntity.() -> LibraryEntryEntity) =
        edited { change().copy(updatedAt = TestStart + after) }
}
