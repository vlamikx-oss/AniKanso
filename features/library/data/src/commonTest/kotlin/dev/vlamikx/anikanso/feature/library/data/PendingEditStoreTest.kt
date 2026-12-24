// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.database.PendingField.COMPLETED_ON
import dev.vlamikx.anikanso.core.database.PendingField.DELETED
import dev.vlamikx.anikanso.core.database.PendingField.NOTES
import dev.vlamikx.anikanso.core.database.PendingField.PROGRESS
import dev.vlamikx.anikanso.core.database.PendingField.REWATCHES
import dev.vlamikx.anikanso.core.database.PendingField.SCORE_RAW
import dev.vlamikx.anikanso.core.database.PendingField.STARTED_ON
import dev.vlamikx.anikanso.core.database.PendingField.STATUS
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** How the Viewer's edits merge into an entry's Pending edit, on a real database (ADR-0066). */
class PendingEditStoreTest {

    /** In the Custom list "First", 3 episodes watched, scored 85, started in January 2026. */
    private val aniLists = libraryEntry(mediaId = 1, customLists = setOf("First"))

    @Test
    fun eachFieldIsStoredWithWhatAniListHas() {
        val cases = listOf<Triple<PendingField, LibraryEntryEntity.() -> LibraryEntryEntity, Pair<String, String>>>(
            Triple(STATUS, { copy(status = MediaListStatus.PAUSED) }, """"CURRENT"""" to """"PAUSED""""),
            Triple(SCORE_RAW, { copy(scoreRaw = 0) }, "85" to "0"),
            Triple(PROGRESS, { copy(progress = 4) }, "3" to "4"),
            Triple(PendingField.PROGRESS_VOLUMES, { copy(progressVolumes = 2) }, "0" to "2"),
            Triple(REWATCHES, { copy(rewatches = 5) }, "0" to "5"),
            Triple(PendingField.PRIVATE, { copy(private = true) }, "false" to "true"),
            Triple(NOTES, { copy(notes = "Mine") }, "null" to """"Mine""""),
            Triple(
                PendingField.HIDDEN_FROM_STATUS_LISTS,
                { copy(hiddenFromStatusLists = true) },
                "false" to "true",
            ),
            Triple(
                PendingField.ADVANCED_SCORES,
                { copy(advancedScores = mapOf("Story" to 9.0, "Audio" to 0.0)) },
                """{"Story":8.5,"Audio":0.0}""" to """{"Story":9.0,"Audio":0.0}""",
            ),
            Triple(
                STARTED_ON,
                { copy(startedYear = null, startedMonth = null, startedDay = null) },
                """{"year":2026,"month":1,"day":null}""" to "null",
            ),
            Triple(
                COMPLETED_ON,
                { copy(completedYear = 2026, completedMonth = 1, completedDay = 16) },
                "null" to """{"year":2026,"month":1,"day":16}""",
            ),
        )
        for ((field, change, expected) in cases) {
            runMergeTest {
                edit(change = change)

                assertEquals(mapOf(field to expected), pending())
                assertEquals(aniLists.entry.change(), stored()?.entry)
            }
        }
    }

    @Test
    fun theCustomListsAreOneField() = runMergeTest {
        edits.save(checkNotNull(stored()).copy(customLists = setOf("Second", "First")))
        assertEquals(mapOf(PendingField.CUSTOM_LISTS to ("""["First"]""" to """["First","Second"]""")), pending())

        edits.save(checkNotNull(stored()).copy(customLists = setOf("First")))
        assertEquals(emptyMap(), pending())
        assertEquals(setOf("First"), stored()?.customLists)
    }

    @Test
    fun laterEditsKeepTheFirstBaseAndTheLastTime() = runMergeTest {
        edit { copy(progress = 4) }
        delay(1.minutes)
        edit { copy(progress = 5, scoreRaw = 90) }
        delay(1.minutes)
        edit { copy(scoreRaw = 95) }

        assertEquals(mapOf(PROGRESS to ("3" to "5"), SCORE_RAW to ("85" to "95")), pending())
        val times = database.libraryEditWriteDao().pending(1).associate { it.field to it.editedAt }
        assertEquals(mapOf(PROGRESS to TestStart + 1.minutes, SCORE_RAW to TestStart + 2.minutes), times)
    }

    @Test
    fun aFieldBackAtItsBaseIsNoLongerPending() = runMergeTest {
        edit { copy(progress = 4, scoreRaw = 90) }
        edit { copy(progress = 3) }

        assertEquals(mapOf(SCORE_RAW to ("85" to "90")), pending())
    }

    @Test
    fun aFinishedRewatchCountsHereAndOnlyItsStatusIsSent() = runMergeTest(aniLists.edited { rewatching(times = 2) }) {
        edit { copy(status = MediaListStatus.COMPLETED, progress = 12, rewatches = 3) }

        assertEquals(3, stored()?.entry?.rewatches)
        assertEquals(mapOf(STATUS to (""""REPEATING"""" to """"COMPLETED""""), PROGRESS to ("3" to "12")), pending())
    }

    @Test
    fun aFinishedRewatchThatIsTakenBackLeavesNothingToSend() = runMergeTest(aniLists.edited { rewatching(times = 2) }) {
        edit { copy(status = MediaListStatus.COMPLETED, progress = 12, rewatches = 3) }
        edit { copy(status = MediaListStatus.REPEATING, progress = 3, rewatches = 2) }

        assertEquals(emptyMap(), pending())
    }

    @Test
    fun aTypedCountIsSentEvenIfItIsAniListsOwn() = runMergeTest(aniLists.edited { rewatching(times = 2) }) {
        edit { completed(times = 3) }
        edit { completed(times = 2) }

        assertEquals("2" to "2", pending()[REWATCHES])
    }

    @Test
    fun aRewatchPickedByMistakeSendsTheCountThatStays() = runMergeTest(aniLists.edited { rewatching(times = 2) }) {
        edit { completed(times = 2) }

        assertEquals("2" to "2", pending()[PendingField.REWATCHES])
    }

    @Test
    fun aRewatchThatAniListNeverHeardOfSendsItsCount() = runMergeTest(aniLists.edited { completed(times = 2) }) {
        edit { rewatching(times = 2) }
        edit { completed(times = 3) }

        assertEquals(mapOf(REWATCHES to ("2" to "3")), pending())

        add(2) { rewatching(times = 0) }
        edit(2) { completed(times = 1) }

        assertEquals(mapOf(STATUS to (null to """"COMPLETED""""), REWATCHES to (null to "1")), pending(2))
    }

    @Test
    fun aDeletionReplacesEveryEditAndKeepsWhatAniListHad() = runMergeTest(aniLists.edited { rewatching(times = 2) }) {
        edit { copy(status = MediaListStatus.COMPLETED, progress = 12, rewatches = 3, notes = "Mine") }

        edits.delete(mediaId = 1)

        assertNull(stored())
        val deleted = database.libraryEditWriteDao().pending(1).single()
        assertEquals(DELETED to "true", deleted.field to deleted.value)
        val had = EditableEntry(aniLists.edited { rewatching(times = 2) }.entry, setOf("First"))
        assertEquals(DeletedEntry.of(had), DeletedEntry.fromJson(checkNotNull(deleted.base)))
    }

    @Test
    fun deletingWhatIsNotInTheLibraryDoesNothing() = runMergeTest {
        edits.delete(mediaId = 2)

        assertEquals(emptyList(), database.libraryEditWriteDao().pending())
    }

    @Test
    fun aNewEntryHasNoBaseAndSendsOnlyWhatWasChosen() = runMergeTest {
        assertTrue(add(2) { copy(progress = 1) })
        assertEquals(mapOf(STATUS to (null to """"PLANNING""""), PROGRESS to (null to "1")), pending(2))

        // AniList still has no entry, so whatever is edited next has no base either, and going back undoes nothing.
        edit(2) { copy(progress = 0, scoreRaw = 70) }
        assertEquals(
            mapOf(STATUS to (null to """"PLANNING""""), PROGRESS to (null to "0"), SCORE_RAW to (null to "70")),
            pending(2),
        )
        assertNull(stored(2)?.entry?.entryId)
        assertEquals(
            listOf("pokemon 2\nポケモン"),
            database.texts("SELECT searchText FROM library_media WHERE mediaId = 2"),
        )
    }

    @Test
    fun deletingAnEntryNeverSavedLeavesNothing() = runMergeTest {
        add(2)
        edits.delete(mediaId = 2)

        assertNull(stored(2))
        assertEquals(emptyMap(), pending(2))
    }

    @Test
    fun addingAnEntryBackEditsTheOneAniListStillHas() = runMergeTest {
        edit { copy(progress = 9) }
        edits.delete(mediaId = 1)

        assertTrue(add(1) { copy(scoreRaw = 85) })

        val entry = checkNotNull(stored()).entry
        assertEquals(aniLists.entry.entryId, entry.entryId)
        assertEquals(aniLists.entry.updatedAt, entry.updatedAt)
        assertEquals(
            mapOf(
                STATUS to (""""CURRENT"""" to """"PLANNING""""),
                PROGRESS to ("3" to "0"),
                PendingField.CUSTOM_LISTS to ("""["First"]""" to "[]"),
                PendingField.ADVANCED_SCORES to ("""{"Story":8.5,"Audio":0.0}""" to "{}"),
                STARTED_ON to ("""{"year":2026,"month":1,"day":null}""" to "null"),
            ),
            pending(),
        )

        // Deleting it again still knows what AniList had.
        edits.delete(mediaId = 1)
        val base = checkNotNull(database.libraryEditWriteDao().pending(1).single().base)
        assertEquals(DeletedEntry.of(EditableEntry(aniLists.entry, setOf("First"))), DeletedEntry.fromJson(base))
    }

    @Test
    fun addingLeavesAnEntryThatIsThereAlone() = runMergeTest {
        assertFalse(add(1))

        assertEquals(aniLists.entry, stored()?.entry)
        assertEquals(emptyMap(), pending())
    }

    private class MergeTest(val database: AppDatabase, val edits: PendingEditStore) {

        suspend fun stored(mediaId: Int = 1): EditableEntry? = database.libraryEditWriteDao().entry(mediaId)?.let {
            EditableEntry(it.entry, database.libraryEditWriteDao().customLists(mediaId).toSet())
        }

        /** The base and the value of each pending field. */
        suspend fun pending(mediaId: Int = 1): Map<PendingField, Pair<String?, String>> =
            database.libraryEditWriteDao().pending(mediaId).associate { it.field to (it.base to it.value) }

        suspend fun edit(mediaId: Int = 1, change: LibraryEntryEntity.() -> LibraryEntryEntity) {
            val stored = checkNotNull(stored(mediaId))
            edits.save(stored.copy(entry = stored.entry.change()))
        }

        suspend fun add(mediaId: Int, change: LibraryEntryEntity.() -> LibraryEntryEntity = { this }): Boolean {
            val new = newEntry(mediaId, MediaListStatus.PLANNING)
            return edits.add(new.copy(entry = new.entry.change()), libraryEntry(mediaId).media)
        }
    }

    private fun runMergeTest(entry: RemoteLibraryEntry = aniLists, test: suspend MergeTest.() -> Unit): TestResult =
        runTest {
            val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
            try {
                database.viewerWriteDao().replace(viewer(id = 7))
                val sync = LibrarySyncEntity(newestUpdatedAt = null, lastFullFetchAt = TestStart)
                // So that an entry added later finds its card.
                database.catalogueDao().upsert(media = listOf(libraryEntry(mediaId = 2).media))
                LibraryStore(database, UndoableRemovals()).write(viewerId = 7, listOf(entry), sync)
                MergeTest(database, PendingEditStore(database, testClock())).test()
            } finally {
                database.close()
            }
        }

    private fun LibraryEntryEntity.completed(times: Int) = copy(status = MediaListStatus.COMPLETED, rewatches = times)

    private fun LibraryEntryEntity.rewatching(times: Int) = copy(status = MediaListStatus.REPEATING, rewatches = times)
}
