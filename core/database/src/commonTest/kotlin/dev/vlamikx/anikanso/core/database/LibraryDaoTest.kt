// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LibraryDaoTest {

    @Test
    fun anEntryComesBackAsStoredWithItsMedia() = runLibraryTest { database ->
        val rows = libraryRows(fullMedia.id)
        database.catalogueDao().upsert(media = listOf(fullMedia))
        database.libraryWriteDao().upsert(listOf(rows))

        val stored = database.libraryDao().entries(fullMedia.type, showAdult = false).first().single()

        assertEquals(rows.entry, stored.entry)
        // Two maps are equal in any order, and the sections have one.
        assertEquals(rows.entry.advancedScores.toList(), stored.entry.advancedScores.toList())
        assertEquals(fullMedia, stored.media.toCard())
    }

    @Test
    fun entriesAreOfOneTypeAndAdultOnesOnlyWhenShown() = runLibraryTest { database ->
        val anime = fullMedia.copy(id = 1, type = MediaType.ANIME, isAdult = false)
        val adult = anime.copy(id = 2, isAdult = true)
        val manga = anime.copy(id = 3, type = MediaType.MANGA)
        database.catalogueDao().upsert(media = listOf(anime, adult, manga))
        database.libraryWriteDao().upsert(listOf(anime, adult, manga).map { libraryRows(it.id) })

        assertEquals(setOf(1), database.shownIds(MediaType.ANIME, showAdult = false))
        assertEquals(setOf(1, 2), database.shownIds(MediaType.ANIME, showAdult = true))
        assertEquals(setOf(3), database.shownIds(MediaType.MANGA, showAdult = false))
        assertEquals(setOf(1, 2, 3), database.libraryWriteDao().mediaIds().toSet())
    }

    @Test
    fun storingAnEntryAgainReplacesItsGenresAndCustomLists() = runLibraryTest { database ->
        database.libraryWriteDao().upsert(listOf(libraryRows(mediaId = 1), libraryRows(mediaId = 2)))
        assertEquals(4, database.rowsIn("library_media_genre"))
        assertEquals(4, database.rowsIn("custom_list_membership"))

        database.libraryWriteDao().upsert(
            listOf(libraryRows(mediaId = 1).copy(genres = setOf("Drama"), customLists = emptySet())),
        )

        assertEquals(2, database.rowsIn("library_entry"))
        assertEquals(3, database.rowsIn("library_media_genre"))
        assertEquals(2, database.rowsIn("custom_list_membership"))
    }

    @Test
    fun deletingAnEntryTakesAllItsRowsAndKeepsItsMedia() = runLibraryTest { database ->
        database.catalogueDao().upsert(media = listOf(fullMedia))
        // More than one statement takes.
        val others = (1_000..2_200).toList()
        database.libraryWriteDao().upsert((others + fullMedia.id).map(::libraryRows))

        database.libraryWriteDao().delete(others)
        assertEquals(listOf(fullMedia.id), database.libraryWriteDao().mediaIds())

        database.libraryWriteDao().delete(listOf(fullMedia.id))
        for (table in listOf("library_entry", "library_media", "library_media_genre", "custom_list_membership")) {
            assertEquals(0, database.rowsIn(table), table)
        }
        assertEquals(1, database.rowsIn("media"))
    }

    @Test
    fun thereIsNoSyncRowUntilTheFirstAndNeverASecond() = runLibraryTest { database ->
        assertNull(database.libraryDao().sync().first())

        val first = LibrarySyncEntity(newestUpdatedAt = null, lastFullFetchAt = TestStart)
        database.libraryWriteDao().setSync(first)
        database.libraryWriteDao().setSync(first.copy(newestUpdatedAt = TestStart))

        assertEquals(first.copy(newestUpdatedAt = TestStart), database.libraryDao().sync().first())
        assertEquals(1, database.rowsIn("library_sync"))
    }

    private suspend fun AppDatabase.shownIds(type: MediaType, showAdult: Boolean): Set<Int> =
        libraryDao().entries(type, showAdult).first().map { it.entry.mediaId }.toSet()

    private fun runLibraryTest(test: suspend (AppDatabase) -> Unit): TestResult = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        test(database)
        database.close()
    }
}

/** An entry with every field set, two genres and two Custom lists. */
internal fun libraryRows(mediaId: Int): LibraryEntryRows = LibraryEntryRows(
    entry = LibraryEntryEntity(
        mediaId = mediaId,
        entryId = 100_000 + mediaId,
        status = MediaListStatus.REPEATING,
        scoreRaw = 85,
        progress = 3,
        progressVolumes = 1,
        rewatches = 2,
        priority = 4,
        private = true,
        notes = "Notes",
        hiddenFromStatusLists = true,
        advancedScores = mapOf("Story" to 8.5, "Audio" to 0.0, "Characters" to 7.0),
        startedYear = 2026,
        startedMonth = 1,
        startedDay = null,
        completedYear = 2026,
        completedMonth = 1,
        completedDay = 14,
        createdAt = null,
        updatedAt = TestStart,
    ),
    media = LibraryMediaEntity(mediaId, synonyms = listOf("Other name"), searchText = "title\nother name"),
    genres = setOf("Action", "Drama"),
    customLists = setOf("First", "Second"),
)
