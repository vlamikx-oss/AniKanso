// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

/** A Sync never writes what waits to be sent, whichever of its two ways it takes (ADR-0066). */
class SyncUnderPendingEditsTest {

    private val first = libraryEntry(mediaId = 1, customLists = setOf("First"))

    @Test
    fun aFieldWithAPendingEditStaysAndTheOthersFollowAniList() = forEachWalk { sync ->
        fetchAll(first)
        actions.incrementProgress(1)

        sync(listOf(first.changed { copy(progress = 7, scoreRaw = 40) }.copy(customLists = setOf("Second"))))

        assertEquals(4 to 40, storedEntry(1).run { progress to scoreRaw })
        assertEquals(listOf("Second"), database.libraryEditWriteDao().customLists(1))
        // The base is still what AniList had when the edit began, so that sending it can tell a Conflict.
        assertEquals("3" to "4", database.libraryEditWriteDao().pending().single().run { base to value })
    }

    @Test
    fun aDeletedEntryDoesNotComeBack() = forEachWalk { sync ->
        fetchAll(first, libraryEntry(mediaId = 2))
        pendingEdits.delete(1)

        sync(listOf(first.changed { copy(progress = 7) }, libraryEntry(mediaId = 2)))

        assertEquals(setOf(2), database.storedIds(MediaType.ANIME))
    }

    @Test
    fun aFinishedRewatchStillCountsOnce() = forEachWalk { sync ->
        val rewatched = first.edited {
            copy(status = MediaListStatus.REPEATING, progress = 11, rewatches = 2)
        }
        fetchAll(rewatched)
        actions.incrementProgress(1)

        sync(listOf(rewatched.changed { copy(scoreRaw = 40) }))

        assertEquals(
            Triple(MediaListStatus.COMPLETED, 3, 40),
            storedEntry(1).run { Triple(status, rewatches, scoreRaw) },
        )
    }

    @Test
    fun anEntryAddedHereAndElsewhereGetsAniListsIdUnderTheEdit() = forEachWalk { sync ->
        fetchAll(first)
        val elsewhere = libraryEntry(mediaId = 2, updatedAt = TestStart + 1.minutes)
        pendingEdits.add(newEntry(mediaId = 2, MediaListStatus.PLANNING), elsewhere.media)

        sync(listOf(elsewhere, first))

        val stored = storedEntry(2)
        assertEquals(elsewhere.entry.entryId, stored.entryId)
        assertEquals(MediaListStatus.PLANNING to 3, stored.status to stored.progress)
    }

    @Test
    fun aFullFetchLeavesAnEntryItMissesToItsPendingEdit() = runStepTest {
        fetchAll(first, libraryEntry(mediaId = 2))
        actions.incrementProgress(1)
        val added = libraryEntry(mediaId = 3).media
        database.catalogueDao().upsert(media = listOf(added))
        pendingEdits.add(newEntry(mediaId = 3, MediaListStatus.PLANNING), added)
        answerChunk()
        answerChunk()
        remote.enqueueEntriesOf(Result.success(FoundEntries(emptyList(), emptySet())))

        assertEquals(SyncOutcome.Done, step.run(person))

        assertEquals(setOf(1, 3), database.storedIds(MediaType.ANIME))
    }

    /** Runs [test] with a Sync that finds these entries by a delta walk, and with one that fetches them all. */
    private fun forEachWalk(test: suspend StepTest.(sync: suspend (List<RemoteLibraryEntry>) -> Unit) -> Unit) {
        runStepTest {
            test { entries ->
                answerPage(*entries.toTypedArray())
                assertEquals(SyncOutcome.Done, step.run(background))
            }
        }
        runStepTest {
            test { entries ->
                answerChunk(*entries.toTypedArray())
                answerChunk()
                assertEquals(SyncOutcome.Done, step.run(person))
            }
        }
    }

    private fun RemoteLibraryEntry.changed(change: LibraryEntryEntity.() -> LibraryEntryEntity) =
        edited { change().copy(updatedAt = TestStart + 1.minutes) }
}
