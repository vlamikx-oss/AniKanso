// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Call
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/** An add that is undone takes back only what it created, also when it has been sent. */
class UndoAddTest {

    /** What AniList makes of the add. It lists the sections of a score that nobody gave. */
    private val created = libraryEntry(mediaId = 2).edited {
        newEntry(2, MediaListStatus.PLANNING).entry.copy(
            entryId = entryId,
            advancedScores = mapOf("Story" to 0.0),
            createdAt = TestStart,
            updatedAt = TestStart,
        )
    }

    /** One from another device, which has the same status. */
    private val theirs = created.edited { copy(notes = "With Mum", scoreRaw = 90) }

    @Test
    fun anEntryThatAniListHadStaysAndTheViewerIsToldOfIt() {
        for (unseen in listOf(theirs, created)) {
            runStepTest {
                add(2)
                answerEntriesOf(unseen)
                val (_, events) = eventsOf { outbox.flush() }
                assertNull(assertIs<OutboxEvent.AlreadyThere>(events.single()).mine)

                actions.undoAdd(2)

                assertKept(unseen)
            }
        }
    }

    @Test
    fun anEntryThatTheAddCreatedIsDeletedThereToo() = runStepTest {
        add(2)
        answerEntriesOf()
        remote.enqueueSave(Result.success(created))
        assertEquals(FlushOutcome.Done to emptyList(), eventsOf { outbox.flush() })

        actions.undoAdd(2)

        assertDeleted()
    }

    @Test
    fun beforeItIsSentNothingIsLeftToSend() = runStepTest {
        add(2)
        actions.undoAdd(2)

        assertEquals(FlushOutcome.Done, outbox.flush())
        assertEquals(emptyList(), remote.calls)
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
    }

    @Test
    fun whileItIsSavedOnlyTheNewEntryIsDeleted() {
        for (saved in listOf(created, theirs)) {
            runStepTest {
                add(2)
                answerEntriesOf()
                remote.enqueueSave(Result.success(saved))
                answerEntriesOf(saved)
                remote.enqueueDelete(Result.success(Unit))
                remote.answersAfter = 10.seconds

                coroutineScope {
                    val flush = async { outbox.flush() }
                    delay(15.seconds)
                    actions.undoAdd(2)
                    flush.await()
                }

                assertEquals(if (saved == created) 1 else 0, deletes())
                assertEquals(if (saved == created) emptySet() else setOf(2), database.storedIds(MediaType.ANIME))
            }
        }
    }

    @Test
    fun afterItsAnswerWasLostOnlyTheNewEntryIsDeleted() {
        for (there in listOf(created, theirs)) {
            runStepTest {
                add(2)
                answerEntriesOf()
                remote.enqueueSave(Result.failure(AppError.Network()))
                assertEquals(FlushOutcome.Offline, outbox.flush())

                actions.undoAdd(2)

                answerEntriesOf(there)
                remote.enqueueDelete(Result.success(Unit))
                assertEquals(FlushOutcome.Done, outbox.flush())
                assertEquals(if (there == created) 1 else 0, deletes())
            }
        }
    }

    /** The flush then tells the Viewer of it. */
    @Test
    fun anEntryThatASyncFoundBeforeTheFlushStays() = runStepTest {
        add(2)
        fetchAll(theirs)

        actions.undoAdd(2)

        answerEntriesOf(theirs)
        val (_, events) = eventsOf { outbox.flush() }
        assertIs<OutboxEvent.AlreadyThere>(events.single())
        assertKept(theirs)
    }

    /** Then the Viewer knew that entry, and wanted it gone before the add. */
    @Test
    fun anEntryAddedBackBeforeItsDeletionWasSentIsDeletedAgain() = runStepTest {
        fetchAll(theirs)
        actions.remove(2)
        add(2, MediaListStatus.CURRENT)

        actions.undoAdd(2)

        answerEntriesOf(theirs)
        remote.enqueueDelete(Result.success(Unit))
        assertEquals(FlushOutcome.Done, outbox.flush())
        assertEquals(1, deletes())
    }

    /** Nothing waits to be sent, and nothing was deleted. */
    private suspend fun StepTest.assertKept(entry: RemoteLibraryEntry) {
        assertEquals(entry.entry, storedEntry(2))
        assertEquals(FlushOutcome.Done, outbox.flush())
        assertEquals(0, deletes())
    }

    private suspend fun StepTest.assertDeleted() {
        assertEquals(emptySet(), database.storedIds(MediaType.ANIME))
        answerEntriesOf(created)
        remote.enqueueDelete(Result.success(Unit))
        assertEquals(FlushOutcome.Done, outbox.flush())
        assertEquals(1, deletes())
    }

    private fun StepTest.deletes(): Int = remote.calls.count { it is Call.Delete }
}
