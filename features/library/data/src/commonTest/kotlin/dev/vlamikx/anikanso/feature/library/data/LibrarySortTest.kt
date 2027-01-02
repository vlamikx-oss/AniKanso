// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.days

/** The order of a tab's rows for each sort, both ways, on a real database. */
class LibrarySortTest {

    @Test
    fun lastUpdatedStartsWithTheNewest() = runSortTest {
        store(
            entry(1) { copy(updatedAt = TestStart - 2.days) },
            entry(2) { copy(updatedAt = null) },
            entry(3) { copy(updatedAt = TestStart) },
            entry(4) { copy(updatedAt = TestStart - 1.days) },
        )

        assertOrder(LibrarySortKey.LAST_UPDATED, natural = listOf(3, 4, 1, 2), reversed = listOf(1, 4, 3, 2))
    }

    @Test
    fun titleIsFoldedAndInTheViewersLanguage() = runSortTest {
        database.viewerWriteDao().replace(viewer(7).copy(titleLanguage = TitleLanguage.ENGLISH))
        store(
            entry(1).titled(romaji = "A", english = "Zebra"),
            entry(2).titled(romaji = "D", english = "Élan"),
            entry(3).titled(romaji = "C", english = "fox"),
            // Without an English title it shows the romaji one.
            entry(4).titled(romaji = "Bear", english = null),
        )

        assertOrder(LibrarySortKey.TITLE, natural = listOf(4, 2, 3, 1), reversed = listOf(1, 3, 2, 4))
    }

    @Test
    fun scoreStartsWithTheHighestAndEndsWithTheUnscored() = runSortTest {
        store(
            entry(1) { copy(scoreRaw = 40) },
            entry(2) { copy(scoreRaw = 0) },
            entry(3) { copy(scoreRaw = 95) },
            entry(4) { copy(scoreRaw = 70) },
        )

        assertOrder(LibrarySortKey.SCORE, natural = listOf(3, 4, 1, 2), reversed = listOf(1, 4, 3, 2))
    }

    @Test
    fun progressStartsWithTheMost() = runSortTest {
        store(
            entry(1) { copy(progress = 9) },
            entry(2) { copy(progress = 0) },
            entry(3) { copy(progress = 100) },
        )

        assertOrder(LibrarySortKey.PROGRESS, natural = listOf(3, 1, 2), reversed = listOf(2, 1, 3))
    }

    @Test
    fun lastAddedStartsWithTheNewest() = runSortTest {
        store(
            entry(1) { copy(createdAt = null) },
            entry(2) { copy(createdAt = TestStart - 1.days) },
            entry(3) { copy(createdAt = TestStart) },
        )

        assertOrder(LibrarySortKey.LAST_ADDED, natural = listOf(3, 2, 1), reversed = listOf(2, 3, 1))
    }

    @Test
    fun startedCountsAPartialDateAsItsFirstDay() = runSortTest {
        store(
            entry(1) { started(2025, 3, 2) },
            entry(2) { started(2025, 3, null) },
            entry(3) { started(2025, null, null) },
            entry(4) { started(2024, 12, 31) },
            entry(5) { started(null, null, null) },
            // Without its year a day can't be placed.
            entry(6) { started(null, 5, 5) },
            entry(7) { started(2025, 2, 28) },
        )

        assertOrder(
            LibrarySortKey.STARTED,
            natural = listOf(1, 2, 7, 3, 4, 5, 6),
            reversed = listOf(4, 3, 7, 2, 1, 5, 6),
        )
    }

    @Test
    fun completedCountsAPartialDateAsItsFirstDay() = runSortTest {
        store(
            entry(1) { completed(2025, 3, 2) },
            entry(2) { completed(null, null, null) },
            entry(3) { completed(2025, null, null) },
            entry(4) { completed(2025, 3, null) },
        )

        assertOrder(LibrarySortKey.COMPLETED, natural = listOf(1, 4, 3, 2), reversed = listOf(3, 4, 1, 2))
    }

    @Test
    fun tiesGoByTitleAndThenIdWhicheverWay() = runSortTest {
        store(
            entry(1).titled(romaji = "Same", english = null),
            entry(3).titled(romaji = "Another", english = null),
            entry(2).titled(romaji = "Same", english = null),
        )

        for (key in LibrarySortKey.entries - LibrarySortKey.TITLE) {
            assertOrder(key, natural = listOf(3, 1, 2), reversed = listOf(3, 1, 2))
        }
        assertOrder(LibrarySortKey.TITLE, natural = listOf(3, 1, 2), reversed = listOf(1, 2, 3))
    }

    @Test
    fun aCustomListAndTheMangaAreSortedToo() = runSortTest {
        store(
            entry(1, customLists = setOf("First")) { copy(scoreRaw = 40, status = MediaListStatus.PAUSED) },
            entry(2, customLists = setOf("First")) { copy(scoreRaw = 60) },
            entry(3, MediaType.MANGA) { copy(scoreRaw = 40) },
            entry(4, MediaType.MANGA) { copy(scoreRaw = 60) },
        )

        assertEquals(listOf(2, 1), ids(LibrarySort(LibrarySortKey.SCORE), tab = LibraryTab.CustomList("First")))
        assertEquals(listOf(4, 3), ids(LibrarySort(LibrarySortKey.SCORE), MediaType.MANGA))
    }

    private class SortTest(val database: AppDatabase, private val repository: LibraryRepositoryImpl) {

        suspend fun store(vararg entries: RemoteLibraryEntry) {
            val sync = LibrarySyncEntity(newestUpdatedAt = null, lastFullFetchAt = TestStart)
            assertEquals(
                Result.success(Unit),
                LibraryStore(database, UndoableRemovals()).write(viewerId = 7, entries.toList(), sync),
            )
        }

        suspend fun assertOrder(key: LibrarySortKey, natural: List<Int>, reversed: List<Int>) {
            assertEquals(natural, ids(LibrarySort(key)), "$key")
            assertEquals(reversed, ids(LibrarySort(key, reversed = true)), "$key, reversed")
        }

        suspend fun ids(sort: LibrarySort, type: MediaType = MediaType.ANIME, tab: LibraryTab? = null): List<Int> =
            assertNotNull(repository.page(type, tab, sort).first()).rows.map { it.media.id }
    }

    private fun runSortTest(test: suspend SortTest.() -> Unit): TestResult = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val database = inMemoryAppDatabase(dispatchers)
        try {
            database.viewerWriteDao().replace(viewer(7))
            SortTest(database, LibraryRepositoryImpl(database, dispatchers, testClock())).test()
        } finally {
            database.close()
        }
    }

    private fun entry(
        mediaId: Int,
        type: MediaType = MediaType.ANIME,
        customLists: Set<String> = emptySet(),
        change: LibraryEntryEntity.() -> LibraryEntryEntity = { this },
    ) = libraryEntry(mediaId, type, customLists = customLists).edited(change)

    private fun LibraryEntryEntity.started(year: Int?, month: Int?, day: Int?) =
        copy(startedYear = year, startedMonth = month, startedDay = day)

    private fun LibraryEntryEntity.completed(year: Int?, month: Int?, day: Int?) =
        copy(completedYear = year, completedMonth = month, completedDay = day)

    private fun RemoteLibraryEntry.titled(romaji: String, english: String?) =
        copy(media = media.copy(title = MediaTitle(romaji, english, native = null)))
}
