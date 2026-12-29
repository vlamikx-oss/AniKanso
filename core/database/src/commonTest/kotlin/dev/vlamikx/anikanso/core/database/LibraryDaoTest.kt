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
import kotlin.time.Duration.Companion.minutes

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
    fun theStatusesAreOfEveryEntryAndFollowThem() = runLibraryTest { database ->
        val planned = libraryRows(mediaId = 1).run { copy(entry = entry.copy(status = MediaListStatus.PLANNING)) }
        database.libraryWriteDao().upsert(listOf(planned, libraryRows(mediaId = 2)))
        val statuses = database.libraryDao().statuses()
        assertEquals(
            setOf(EntryStatus(1, MediaListStatus.PLANNING), EntryStatus(2, MediaListStatus.REPEATING)),
            statuses.first().toSet(),
        )

        database.libraryWriteDao().delete(listOf(2))
        assertEquals(listOf(EntryStatus(1, MediaListStatus.PLANNING)), statuses.first())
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

    @Test
    fun statusListsLeaveOutHiddenEntriesAndCustomListsDoNot() = runLibraryTest { database ->
        val anime = fullMedia.copy(id = 1, type = MediaType.ANIME, isAdult = false)
        val media = listOf(
            anime,
            anime.copy(id = 2),
            anime.copy(id = 3, isAdult = true),
            anime.copy(id = 4, type = MediaType.MANGA),
        )
        database.catalogueDao().upsert(media = media)
        database.libraryWriteDao().upsert(
            media.map { card ->
                libraryRows(card.id).let { it.copy(entry = it.entry.copy(hiddenFromStatusLists = card.id == 2)) }
            },
        )
        val dao = database.libraryDao()
        val rereading = MediaListStatus.REPEATING

        for ((showAdult, status, list) in listOf(
            Triple(false, setOf(1), setOf(1, 2)),
            Triple(true, setOf(1, 3), setOf(1, 2, 3)),
        )) {
            assertEquals(status, dao.entriesWithStatus(MediaType.ANIME, rereading, showAdult).first().ids())
            assertEquals(
                listOf(StatusCount(rereading, status.size)),
                dao.statusCounts(MediaType.ANIME, showAdult).first(),
            )
            assertEquals(list, dao.entriesInCustomList(MediaType.ANIME, "First", showAdult).first().ids())
            assertEquals(list, dao.entriesWithStatusOrOf(emptySet(), setOf(1, 2, 3, 9), showAdult).first().ids())
            assertEquals(
                setOf(CustomListCount("First", list.size), CustomListCount("Second", list.size)),
                dao.customListCounts(MediaType.ANIME, showAdult).first().toSet(),
            )
        }
        assertEquals(emptySet(), dao.entriesWithStatus(MediaType.ANIME, MediaListStatus.CURRENT, true).first().ids())
    }

    @Test
    fun theStatsCountEveryEntry() = runLibraryTest { database ->
        // Adult, and only on its Custom lists.
        val media = fullMedia.copy(id = 1, isAdult = true)
        database.catalogueDao().upsert(media = listOf(media))
        database.libraryWriteDao().upsert(listOf(libraryRows(media.id)))

        val counted = with(libraryRows(media.id).entry) {
            CountedEntry(
                media.type,
                status,
                media.format,
                media.episodes,
                media.chapters,
                scoreRaw,
                progress,
                rewatches,
            )
        }
        assertEquals(listOf(counted), database.libraryDao().countedEntries().first())
    }

    @Test
    fun entriesOfSomeStatusesComeWithTheOnesAskedForByMedia() = runLibraryTest { database ->
        val dao = database.libraryDao()
        assertEquals(false, dao.hasEntries(showAdult = true))
        val anime = fullMedia.copy(id = 1, type = MediaType.ANIME, isAdult = false)
        val adult = anime.copy(id = 2, isAdult = true)
        database.catalogueDao().upsert(media = listOf(adult))
        database.libraryWriteDao().upsert(listOf(libraryRows(adult.id)))
        assertEquals(false, dao.hasEntries(showAdult = false))
        assertEquals(true, dao.hasEntries(showAdult = true))

        val media = listOf(anime, anime.copy(id = 3, type = MediaType.MANGA), anime.copy(id = 4), anime.copy(id = 5))
        database.catalogueDao().upsert(media = media)
        database.libraryWriteDao().upsert(
            media.map { card ->
                val status = if (card.id < 4) MediaListStatus.REPEATING else MediaListStatus.COMPLETED
                libraryRows(card.id).let { it.copy(entry = it.entry.copy(status = status)) }
            },
        )

        val rereading = setOf(MediaListStatus.REPEATING)
        assertEquals(setOf(1, 3), dao.entriesWithStatusOrOf(rereading, emptySet(), showAdult = false).first().ids())
        assertEquals(setOf(1, 3, 5), dao.entriesWithStatusOrOf(rereading, setOf(1, 2, 5), false).first().ids())
        assertEquals(setOf(1, 2, 3), dao.entriesWithStatusOrOf(rereading, emptySet(), showAdult = true).first().ids())
    }

    @Test
    fun anEntryHasOnePendingEditHoweverManyFieldsItChanged() = runLibraryTest { database ->
        val dao = database.libraryDao()
        assertEquals(
            PendingEditCount(count = 0, oldestEditedAt = null, lastEditedAt = null),
            dao.pendingEdits().first(),
        )

        val later = TestStart + 1.minutes
        val status = testPendingEdit.copy(field = PendingField.STATUS, value = "\"COMPLETED\"", editedAt = later)
        val deleted = PendingEditEntity(mediaId = 2, PendingField.DELETED, base = "{}", value = "true", later)
        database.libraryEditWriteDao().upsertPending(listOf(status, testPendingEdit, deleted))

        assertEquals(
            PendingEditCount(count = 2, oldestEditedAt = TestStart, lastEditedAt = later),
            dao.pendingEdits().first(),
        )
    }

    private fun List<LibraryEntryWithMedia>.ids(): Set<Int> = map { it.entry.mediaId }.toSet()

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
