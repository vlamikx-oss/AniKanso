// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Call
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

/**
 * The Viewer adds a title that AniList has an entry of already, which this device doesn't know: the Library was never
 * fetched, or another device added it since the last Sync. Nobody here has seen that entry, so nothing replaces it.
 */
class AddOverUnseenEntryTest {

    private val known = libraryEntry(mediaId = 1)
    private val unseen = libraryEntry(mediaId = 2)

    @Test
    fun aniListsEntryStaysHoweverOldItIsAndUseMineReplacesIt() {
        for (fetched in listOf(false, true)) {
            for (changedAt in listOf((-1).hours, 1.minutes)) {
                runStepTest {
                    if (fetched) fetchAll(known)
                    addCompleted()
                    val theirs = unseen.changed(changedAt)
                    answerEntriesOf(theirs)

                    val (outcome, events) = eventsOf { outbox.flush() }

                    assertEquals(FlushOutcome.Done, outcome, "$fetched $changedAt")
                    assertEquals(emptyList(), saves())
                    assertEquals(theirs.entry, storedEntry(2))
                    assertNull(outbox.pending.first())
                    val event = assertIs<OutboxEvent.AlreadyThere>(events.single())
                    assertEquals(2 to unseen.media.title, event.mediaId to event.title)

                    outbox.bringBack(checkNotNull(event.mine))
                    answerEntriesOf(theirs)
                    remote.enqueueSave(Result.success(theirs))
                    assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })
                    val mine = setOf(PendingField.STATUS, PendingField.PROGRESS, PendingField.COMPLETED_ON)
                    assertEquals(mine, saves().single().fields.keys)
                }
            }
        }
    }

    @Test
    fun aScoreGivenToTheAddGivesWayTooAndUseMineBringsItBack() = runStepTest {
        val theirs = unseen.edited { copy(scoreRaw = 90) }
        database.viewerWriteDao().replace(viewer(id = 7).copy(scoreFormat = ScoreFormat.POINT_10))
        add(2)
        entries.pickScore(2, 6.0)
        answerEntriesOf(theirs)

        val (_, events) = eventsOf { outbox.flush() }

        assertEquals(emptyList(), saves())
        assertEquals(90, storedEntry(2).scoreRaw)

        outbox.bringBack(checkNotNull(assertIs<OutboxEvent.AlreadyThere>(events.single()).mine))
        assertEquals("90" to "60", pendingEdit(2)[PendingField.SCORE_RAW])
    }

    @Test
    fun itStaysTooWhenASyncFindsItBeforeTheFlush() = runStepTest {
        addCompleted()
        fetchAll(unseen)
        answerEntriesOf(unseen)

        val (_, events) = eventsOf { outbox.flush() }

        assertEquals(emptyList(), saves())
        assertEquals(unseen.entry, storedEntry(2))
        assertIs<OutboxEvent.AlreadyThere>(events.single())
    }

    @Test
    fun anAddThatIsRemovedBeforeTheFlushTouchesNothing() = runStepTest {
        addCompleted()
        actions.remove(2)

        assertEquals(FlushOutcome.Done, outbox.flush())

        assertEquals(emptyList(), remote.calls)
    }

    @Test
    fun aRemoveAfterASyncFoundItKeepsItToo() = runStepTest {
        addCompleted()
        fetchAll(unseen)
        actions.remove(2)
        answerEntriesOf(unseen)

        val (outcome, events) = eventsOf { outbox.flush() }

        assertEquals(FlushOutcome.Done, outcome)
        assertEquals(emptyList(), deletes())
        assertEquals(unseen.entry, storedEntry(2))

        // Now the Viewer has been told of it.
        outbox.bringBack(assertIs<OutboxEvent.DeletionLost>(events.single()).deletion)
        answerEntriesOf(unseen)
        remote.enqueueDelete(Result.success(Unit))
        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })
        assertEquals(1, deletes().size)
    }

    @Test
    fun aRemoveWhileTheFlushSavesToItKeepsItToo() = runStepTest {
        add(2)
        edit(2) { copy(scoreRaw = 90) }
        val theirs = unseen.edited { copy(status = MediaListStatus.PLANNING, scoreRaw = 0) }
        val saved = theirs.edited { copy(scoreRaw = 90, updatedAt = TestStart + 10.seconds) }
        answerEntriesOf(theirs)
        remote.enqueueSave(Result.success(saved))
        answerEntriesOf(saved)
        remote.answersAfter = 10.seconds

        val (_, events) = eventsOf {
            coroutineScope {
                val flush = async { outbox.flush() }
                delay(15.seconds)
                actions.remove(2)
                flush.await()
            }
        }

        assertEquals(emptyList(), deletes())
        assertEquals(saved.entry, storedEntry(2))
        assertIs<OutboxEvent.AlreadyThere>(events.first())
        assertIs<OutboxEvent.DeletionLost>(events.last())
    }

    @Test
    fun oneThatTheAppCantReadIsLeftAlone() = runStepTest {
        addCompleted()
        remote.enqueueEntriesOf(Result.success(FoundEntries(emptyList(), setOf(2))))

        val (_, events) = eventsOf { outbox.flush() }

        assertEquals(emptyList(), saves())
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
        assertIs<OutboxEvent.Rejected>(events.single())
    }

    /** That one the Viewer knows: they added it here. */
    @Test
    fun theirOwnAddWhoseAnswerWasLostIsNoOther() = runStepTest {
        add(2, MediaListStatus.CURRENT)
        answerEntriesOf()
        remote.enqueueSave(Result.failure(AppError.Network()))
        assertEquals(FlushOutcome.Offline, outbox.flush())
        edit(2) { copy(status = MediaListStatus.PAUSED) }

        val taken = unseen.edited { newEntry(2, MediaListStatus.CURRENT).entry.copy(entryId = entryId) }
        answerEntriesOf(taken)
        remote.enqueueSave(Result.success(taken.edited { copy(status = MediaListStatus.PAUSED) }))

        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })
        assertEquals(mapOf(PendingField.STATUS to "\"PAUSED\""), saves().last().fields)
    }

    /** As a pick of Completed does. */
    private suspend fun StepTest.addCompleted() {
        database.catalogueDao().upsert(media = listOf(unseen.media))
        val completed = newEntry(2, MediaListStatus.COMPLETED).let {
            it.copy(
                entry = it.entry.copy(progress = 12, completedYear = 2026, completedMonth = 1, completedDay = 2),
            )
        }
        pendingEdits.add(completed, unseen.media)
    }

    private fun StepTest.saves(): List<Call.Save> = remote.calls.filterIsInstance<Call.Save>()

    private fun StepTest.deletes(): List<Call.Delete> = remote.calls.filterIsInstance<Call.Delete>()

    private fun RemoteLibraryEntry.changed(after: Duration) = edited { copy(updatedAt = TestStart + after) }
}
