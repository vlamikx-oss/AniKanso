// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.library.domain.LibraryPage
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.library.domain.TabCount
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

class LibraryRepositoryImplTest {

    @Test
    fun thereIsNoPageUntilTheFirstFullFetch() = runRepositoryTest {
        repository.page(MediaType.ANIME, tab = null).test {
            assertNull(awaitItem())

            store(libraryEntry(mediaId = 1))

            assertEquals(listOf(1), assertNotNull(awaitItem()).ids())
        }
    }

    @Test
    fun theStatusTabsComeInAFixedOrderAndThenTheCustomListsInTheViewers() = runRepositoryTest {
        database.viewerWriteDao().replace(viewer(7).copy(animeCustomLists = listOf("B", "Empty", "A")))
        store(
            libraryEntry(mediaId = 1).with(MediaListStatus.DROPPED),
            libraryEntry(mediaId = 2, customLists = setOf("A", "B")).with(MediaListStatus.PAUSED),
            libraryEntry(mediaId = 3).with(MediaListStatus.COMPLETED),
            libraryEntry(mediaId = 4, customLists = setOf("A")).with(MediaListStatus.PLANNING),
            libraryEntry(mediaId = 5).with(MediaListStatus.REPEATING),
            libraryEntry(mediaId = 6).with(MediaListStatus.CURRENT),
            libraryEntry(mediaId = 7).with(MediaListStatus.CURRENT),
        )

        assertEquals(
            listOf(
                status(MediaListStatus.CURRENT, 2),
                status(MediaListStatus.REPEATING, 1),
                status(MediaListStatus.PLANNING, 1),
                status(MediaListStatus.COMPLETED, 1),
                status(MediaListStatus.PAUSED, 1),
                status(MediaListStatus.DROPPED, 1),
                list("B", 1),
                list("A", 2),
            ),
            page().tabs,
        )
        assertEquals(setOf(2, 4), page(tab = LibraryTab.CustomList("A")).ids().toSet())
    }

    @Test
    fun emptyTabsAreLeftOutExceptTheFirst() = runRepositoryTest {
        store(libraryEntry(mediaId = 1).with(MediaListStatus.PLANNING))

        val page = page()

        assertEquals(listOf(status(MediaListStatus.CURRENT, 0), status(MediaListStatus.PLANNING, 1)), page.tabs)
        assertEquals(LibraryTab.Status(MediaListStatus.CURRENT), page.selected)
        assertEquals(emptyList(), page.rows)
    }

    @Test
    fun aTypeWithNothingInItHasNoTabs() = runRepositoryTest {
        store(libraryEntry(mediaId = 1))

        val page = page(MediaType.MANGA, LibraryTab.Status(MediaListStatus.CURRENT))

        assertEquals(emptyList(), page.tabs)
        assertNull(page.selected)
        assertEquals(emptyList(), page.rows)
    }

    @Test
    fun aHiddenEntryShowsOnlyInItsCustomLists() = runRepositoryTest {
        val hidden = libraryEntry(mediaId = 1, customLists = setOf("First"))
        store(hidden.copy(entry = hidden.entry.copy(hiddenFromStatusLists = true)), libraryEntry(mediaId = 2))

        assertEquals(listOf(status(MediaListStatus.CURRENT, 1), list("First", 1)), page().tabs)
        assertEquals(listOf(2), page().ids())
        assertEquals(listOf(1), page(tab = LibraryTab.CustomList("First")).ids())
    }

    @Test
    fun aTabThatIsGoneGivesWayToTheFirst() = runRepositoryTest {
        store(libraryEntry(mediaId = 1))

        for (gone in listOf(LibraryTab.Status(MediaListStatus.DROPPED), LibraryTab.CustomList("Deleted"))) {
            assertEquals(LibraryTab.Status(MediaListStatus.CURRENT), page(tab = gone).selected)
        }
    }

    @Test
    fun adultEntriesLeaveTheTabsAndCountsAndComeBackAtOnce() = runRepositoryTest {
        val adult = libraryEntry(mediaId = 1, customLists = setOf("First")).with(MediaListStatus.PAUSED)
        store(adult.copy(media = adult.media.copy(isAdult = true)), libraryEntry(mediaId = 2))

        repository.page(MediaType.ANIME, LibraryTab.CustomList("First")).test {
            val without = assertNotNull(awaitItem())
            assertEquals(listOf(status(MediaListStatus.CURRENT, 1)), without.tabs)
            assertEquals(listOf(2), without.ids())

            database.viewerWriteDao().replace(viewer(7).copy(displayAdultContent = true))

            val with = assertNotNull(awaitItem())
            assertEquals(
                listOf(status(MediaListStatus.CURRENT, 1), status(MediaListStatus.PAUSED, 1), list("First", 1)),
                with.tabs,
            )
            assertEquals(listOf(1), with.ids())
        }
    }

    @Test
    fun theLastUpdatedComesFirstAndTiesGoByTheShownTitle() = runRepositoryTest {
        database.viewerWriteDao().replace(viewer(7).copy(titleLanguage = TitleLanguage.ENGLISH))
        val unknown = libraryEntry(mediaId = 1)
        store(
            unknown.copy(entry = unknown.entry.copy(updatedAt = null)),
            libraryEntry(mediaId = 2, updatedAt = TestStart - 1.minutes),
            libraryEntry(mediaId = 3).titled(romaji = "A", english = "Zebra"),
            libraryEntry(mediaId = 4).titled(romaji = "B", english = "élan"),
            libraryEntry(mediaId = 6).titled(romaji = "C", english = "Fox"),
            libraryEntry(mediaId = 5).titled(romaji = "D", english = "Fox"),
        )

        assertEquals(listOf(4, 5, 6, 3, 2, 1), page().ids())
    }

    @Test
    fun anEditCountsAsTheLastUpdate() = runRepositoryTest {
        store(
            libraryEntry(mediaId = 1, updatedAt = TestStart - 2.minutes),
            libraryEntry(mediaId = 2, updatedAt = TestStart - 1.minutes),
            libraryEntry(mediaId = 3, updatedAt = TestStart + 1.minutes),
        )

        edit(mediaId = 1) { copy(progress = 4) }

        assertEquals(listOf(3, 1, 2), page().ids())
    }

    @Test
    fun heldRowsKeepTheirPlacesAndFollowTheirEntries() = runRepositoryTest {
        store(libraryEntry(mediaId = 1), libraryEntry(mediaId = 2), libraryEntry(mediaId = 3))
        val watching = LibraryTab.Status(MediaListStatus.CURRENT)

        repository.page(MediaType.ANIME, watching, held = listOf(3, 1)).test {
            // The second joined after the rows were read.
            assertEquals(listOf(3, 1), assertNotNull(awaitItem()).ids())

            edit(mediaId = 1) { copy(status = MediaListStatus.PAUSED) }
            val left = assertNotNull(expectMostRecentPage())
            assertEquals(
                listOf(3 to MediaListStatus.CURRENT, 1 to MediaListStatus.PAUSED),
                left.rows.map { it.media.id to it.status },
            )
            assertEquals(listOf(status(MediaListStatus.CURRENT, 2), status(MediaListStatus.PAUSED, 1)), left.tabs)

            edits.delete(mediaId = 3)
            assertEquals(listOf(1), assertNotNull(expectMostRecentPage()).ids())
        }
    }

    @Test
    fun aHeldRowLeavesTheStatusTabOnceItIsHiddenAndComesBackToItsPlace() = runRepositoryTest {
        store(libraryEntry(mediaId = 1, customLists = setOf("First")), libraryEntry(mediaId = 2))
        val watching = LibraryTab.Status(MediaListStatus.CURRENT)

        repository.page(MediaType.ANIME, watching, held = listOf(1, 2)).test {
            assertEquals(listOf(1, 2), assertNotNull(awaitItem()).ids())

            edit(mediaId = 1) { copy(hiddenFromStatusLists = true) }
            val hidden = assertNotNull(expectMostRecentPage())
            assertEquals(listOf(2), hidden.ids())
            assertEquals(listOf(status(MediaListStatus.CURRENT, 1), list("First", 1)), hidden.tabs)
            assertEquals(listOf(1), page(tab = LibraryTab.CustomList("First")).ids())
            assertEquals(
                setOf(1, 2),
                assertNotNull(repository.search(MediaType.ANIME, LibrarySearch()).first()).ids().toSet(),
            )

            edit(mediaId = 1) { copy(hiddenFromStatusLists = false) }
            assertEquals(listOf(1, 2), assertNotNull(expectMostRecentPage()).ids())
        }
    }

    @Test
    fun aHeldRowMovesBetweenTheCustomListTabsWithItsSet() = runRepositoryTest {
        store(
            libraryEntry(mediaId = 1, customLists = setOf("First")),
            libraryEntry(mediaId = 2, customLists = setOf("First")),
        )

        repository.page(MediaType.ANIME, LibraryTab.CustomList("First"), held = listOf(1, 2)).test {
            assertEquals(listOf(1, 2), assertNotNull(awaitItem()).ids())

            edit(mediaId = 1, customLists = setOf("Second"))
            val moved = assertNotNull(expectMostRecentPage())
            assertEquals(listOf(2), moved.ids())
            assertEquals(listOf(status(MediaListStatus.CURRENT, 2), list("First", 1), list("Second", 1)), moved.tabs)
            assertEquals(listOf(1), page(tab = LibraryTab.CustomList("Second")).ids())

            edit(mediaId = 1, customLists = setOf("First"))
            assertEquals(listOf(1, 2), assertNotNull(expectMostRecentPage()).ids())

            // Another status is no reason to leave a Custom list.
            edit(mediaId = 1) { copy(status = MediaListStatus.PAUSED) }
            assertEquals(listOf(1, 2), assertNotNull(expectMostRecentPage()).ids())
        }
    }

    @Test
    fun aHeldTabStaysOnceItsLastRowLeft() = runRepositoryTest {
        store(libraryEntry(mediaId = 1).with(MediaListStatus.REPEATING), libraryEntry(mediaId = 2))
        val rewatching = LibraryTab.Status(MediaListStatus.REPEATING)
        edit(mediaId = 1) { copy(status = MediaListStatus.COMPLETED) }

        val held = assertNotNull(repository.page(MediaType.ANIME, rewatching, held = listOf(1)).first())

        assertEquals(rewatching, held.selected)
        assertEquals(listOf(1), held.ids())
        assertEquals(
            listOf(
                status(MediaListStatus.CURRENT, 1),
                status(MediaListStatus.REPEATING, 0),
                status(MediaListStatus.COMPLETED, 1),
            ),
            held.tabs,
        )
        assertEquals(LibraryTab.Status(MediaListStatus.CURRENT), page(tab = rewatching).selected)
    }

    @Test
    fun aRowSaysHowManyEpisodesAired() = runRepositoryTest {
        val airing = libraryEntry(mediaId = 1)
        store(airing.copy(media = airing.media.copy(nextAiringEpisode = AiringEpisode(8, TestStart + 1.minutes))))

        assertEquals(7, page().rows.single().airedEpisodes)

        val next = AiringEpisode(9, TestStart + 7.days)
        database.airingScheduleWriteDao().replace(
            from = TestStart,
            keptSince = TestStart,
            listOf(AiringScheduleEntity(1, 8, TestStart), AiringScheduleEntity(1, next.episode, next.airingAt)),
        )
        val row = page().rows.single()
        assertEquals(8 to next, row.airedEpisodes to row.media.nextAiringEpisode)
    }

    private class RepositoryTest(
        val database: AppDatabase,
        val repository: LibraryRepositoryImpl,
        val edits: PendingEditStore,
        private val scheduler: TestCoroutineScheduler,
    ) {

        /** The entry stays in its Custom lists, unless [customLists] are others. */
        suspend fun edit(
            mediaId: Int,
            customLists: Set<String>? = null,
            change: LibraryEntryEntity.() -> LibraryEntryEntity = { this },
        ) {
            val dao = database.libraryEditWriteDao()
            val stored = checkNotNull(dao.entry(mediaId)).entry
            edits.save(EditableEntry(stored.change(), customLists ?: dao.customLists(mediaId).toSet()))
        }

        /** The page once everything that an edit changes has been read: the counts and the rows come one by one. */
        fun ReceiveTurbine<LibraryPage?>.expectMostRecentPage(): LibraryPage? {
            scheduler.advanceUntilIdle()
            return expectMostRecentItem()
        }

        suspend fun store(vararg entries: RemoteLibraryEntry) {
            val sync = LibrarySyncEntity(newestUpdatedAt = null, lastFullFetchAt = TestStart)
            assertEquals(
                Result.success(Unit),
                LibraryStore(database, UndoableRemovals()).write(viewerId = 7, entries.toList(), sync),
            )
        }

        suspend fun page(type: MediaType = MediaType.ANIME, tab: LibraryTab? = null): LibraryPage =
            assertNotNull(repository.page(type, tab).first())
    }

    private fun runRepositoryTest(test: suspend RepositoryTest.() -> Unit): TestResult = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val database = inMemoryAppDatabase(dispatchers)
        try {
            database.viewerWriteDao().replace(viewer(7))
            RepositoryTest(
                database,
                LibraryRepositoryImpl(database, dispatchers, testClock()),
                PendingEditStore(database, testClock()),
                testScheduler,
            ).test()
        } finally {
            database.close()
        }
    }

    private fun LibraryPage.ids() = rows.map { it.media.id }

    private fun status(status: MediaListStatus, count: Int) = TabCount(LibraryTab.Status(status), count)

    private fun list(name: String, count: Int) = TabCount(LibraryTab.CustomList(name), count)

    private fun RemoteLibraryEntry.with(status: MediaListStatus) = copy(entry = entry.copy(status = status))

    private fun RemoteLibraryEntry.titled(romaji: String, english: String) =
        copy(media = media.copy(title = MediaTitle(romaji, english, native = null)))
}
