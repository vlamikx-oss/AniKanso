// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.library.domain.LibraryFilters
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock

/** The Library's search on a real database. */
class LibrarySearchTest {

    @Test
    fun everyWordIsSomewhereInTheTitlesOrTheSynonyms() = runSearchTest {
        store(
            titled(1, "Shingeki no Kyojin", english = "Attack on Titan", native = "進撃の巨人", synonyms = listOf("AoT")),
            titled(2, "Pokémon", native = "ポケットモンスター", synonyms = listOf("Pocket Monsters")),
            titled(3, "Titania", english = "Titania"),
            titled(4, "Mob Psycho 100%", synonyms = listOf("""Back\slash""", "Snake_case")),
            titled(5, "Mob Psycho 1000", synonyms = listOf("Back slash", "Snake case")),
        )

        val found = mapOf(
            "" to setOf(1, 2, 3, 4, 5),
            "   " to setOf(1, 2, 3, 4, 5),
            "attack titan" to setOf(1),
            "TITAN  attack " to setOf(1),
            "titan" to setOf(1, 3),
            // One word from the romaji title and one from a synonym.
            "kyojin aot" to setOf(1),
            "titan pokemon" to emptySet(),
            "進撃" to setOf(1),
            "pokemon" to setOf(2),
            "POKÉMON" to setOf(2),
            "Pokémon" to setOf(2),
            "pócket mönsters" to setOf(2),
            // What stands for something else in a pattern stands for itself.
            "100%" to setOf(4),
            "%" to setOf(4),
            "_" to setOf(4),
            "e_c" to setOf(4),
            """\""" to setOf(4),
            """k\s""" to setOf(4),
            // No match runs from one name into the next.
            "kyojinattack" to emptySet(),
            "\"" to emptySet(),
            "'" to emptySet(),
        )
        for ((query, ids) in found) assertEquals(ids, search(query).toSet(), "\"$query\"")
    }

    @Test
    fun itFindsEveryStatusOfTheTypeAndTheEntriesHiddenFromStatusLists() = runSearchTest {
        val hidden = libraryEntry(mediaId = 100)
        store(
            *MediaListStatus.entries.mapIndexed { index, status -> withStatus(index + 1, status) }.toTypedArray(),
            hidden.edited { copy(hiddenFromStatusLists = true) },
            libraryEntry(mediaId = 200, type = MediaType.MANGA),
        )

        val everyStatus = List(MediaListStatus.entries.size) { it + 1 }.toSet()
        assertEquals(everyStatus + 100, search("pokemon").toSet())
        assertEquals(listOf(200), search("pokemon", type = MediaType.MANGA))
    }

    @Test
    fun adultEntriesAreFoundOnlyWhileTheyAreShown() = runSearchTest {
        val adult = libraryEntry(mediaId = 1)
        store(
            adult.copy(media = adult.media.copy(isAdult = true, genres = listOf("Hentai"))),
            libraryEntry(mediaId = 2),
        )

        assertEquals(listOf(2), search("pokemon"))
        assertEquals(listOf("Action", "Drama"), repository.genres(MediaType.ANIME).first())

        database.viewerWriteDao().replace(viewer(7).copy(displayAdultContent = true))

        assertEquals(setOf(1, 2), search("pokemon").toSet())
        assertEquals(listOf("Action", "Drama", "Hentai"), repository.genres(MediaType.ANIME).first())
    }

    @Test
    fun theFiltersEachNarrowIt() = runSearchTest {
        store(
            withStatus(1, MediaListStatus.CURRENT)
                .about(MediaFormat.TV, MediaStatus.RELEASING, 2020, listOf("Action", "Drama")),
            withStatus(2, MediaListStatus.PAUSED)
                .about(MediaFormat.MOVIE, MediaStatus.FINISHED, 2010, listOf("Action")),
            withStatus(3, MediaListStatus.DROPPED)
                .about(MediaFormat.OVA, MediaStatus.CANCELLED, 1999, listOf("Drama", "Horror")),
            // Nothing is known about it.
            withStatus(4, MediaListStatus.PLANNING).about(format = null, airing = null, year = null, emptyList()),
        )

        val found = mapOf(
            LibraryFilters() to setOf(1, 2, 3, 4),
            LibraryFilters(statuses = setOf(MediaListStatus.CURRENT, MediaListStatus.PAUSED)) to setOf(1, 2),
            LibraryFilters(formats = setOf(MediaFormat.TV, MediaFormat.OVA)) to setOf(1, 3),
            LibraryFilters(airing = setOf(MediaStatus.FINISHED, MediaStatus.CANCELLED)) to setOf(2, 3),
            LibraryFilters(genres = setOf("Action")) to setOf(1, 2),
            LibraryFilters(genres = setOf("Action", "Drama")) to setOf(1),
            LibraryFilters(genres = setOf("Action", "Horror")) to emptySet(),
            LibraryFilters(excludedGenres = setOf("Action", "Horror")) to setOf(4),
            LibraryFilters(genres = setOf("Drama"), excludedGenres = setOf("Horror")) to setOf(1),
            LibraryFilters(fromYear = 2010) to setOf(1, 2),
            LibraryFilters(toYear = 2010) to setOf(2, 3),
            LibraryFilters(fromYear = 2010, toYear = 2010) to setOf(2),
            LibraryFilters(formats = setOf(MediaFormat.TV), fromYear = 2021) to emptySet(),
        )
        for ((filters, ids) in found) assertEquals(ids, search(filters = filters).toSet(), "$filters")
        assertEquals(listOf(2), search("2", LibraryFilters(genres = setOf("Action"))))
    }

    @Test
    fun whatItFindsIsInTheOrderOfTheSort() = runSearchTest {
        store(titled(1, "Beta"), titled(2, "Alpha"), titled(3, "Gamma"))

        assertEquals(listOf(2, 1, 3), search(sort = LibrarySort(LibrarySortKey.TITLE)))
        assertEquals(listOf(3, 1, 2), search(sort = LibrarySort(LibrarySortKey.TITLE, reversed = true)))
    }

    @Test
    fun heldRowsStayAndFollowTheirEntries() = runSearchTest {
        store(libraryEntry(mediaId = 1), libraryEntry(mediaId = 2), libraryEntry(mediaId = 3))
        val watching = LibrarySearch(filters = LibraryFilters(statuses = setOf(MediaListStatus.CURRENT)))
        val stored = checkNotNull(database.libraryEditWriteDao().entry(mediaId = 1)).entry
        PendingEditStore(database, clock)
            .save(EditableEntry(stored.copy(status = MediaListStatus.PAUSED), customLists = emptySet()))

        val held = assertNotNull(repository.search(MediaType.ANIME, watching, held = listOf(3, 1)).first())

        assertEquals(
            listOf(3 to MediaListStatus.CURRENT, 1 to MediaListStatus.PAUSED),
            held.rows.map { it.media.id to it.status },
        )
    }

    @Test
    fun itFindsNothingAtAllUntilTheFirstFullFetch() = runSearchTest {
        repository.search(MediaType.ANIME, LibrarySearch("pokemon")).test {
            assertNull(awaitItem())

            store(libraryEntry(mediaId = 1))

            val page = assertNotNull(awaitItem())
            assertEquals(listOf(1), page.rows.map { it.media.id })
            assertNull(page.selected)
        }
    }

    private class SearchTest(val database: AppDatabase, val repository: LibraryRepositoryImpl, val clock: Clock) {

        suspend fun store(vararg entries: RemoteLibraryEntry) {
            val sync = LibrarySyncEntity(newestUpdatedAt = null, lastFullFetchAt = TestStart)
            assertEquals(
                Result.success(Unit),
                LibraryStore(database, UndoableRemovals()).write(viewerId = 7, entries.toList(), sync),
            )
        }

        /** The media of what is found, in its order. */
        suspend fun search(
            query: String = "",
            filters: LibraryFilters = LibraryFilters(),
            type: MediaType = MediaType.ANIME,
            sort: LibrarySort = LibrarySort(),
        ): List<Int> {
            val page = repository.search(type, LibrarySearch(query, filters), sort).first()
            return assertNotNull(page).rows.map { it.media.id }
        }
    }

    private fun runSearchTest(test: suspend SearchTest.() -> Unit): TestResult = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val database = inMemoryAppDatabase(dispatchers)
        try {
            database.viewerWriteDao().replace(viewer(7))
            SearchTest(database, LibraryRepositoryImpl(database, dispatchers, testClock()), testClock()).test()
        } finally {
            database.close()
        }
    }

    private fun withStatus(mediaId: Int, status: MediaListStatus) =
        libraryEntry(mediaId).edited { copy(status = status) }

    private fun titled(
        mediaId: Int,
        romaji: String,
        english: String? = null,
        native: String? = null,
        synonyms: List<String> = emptyList(),
    ): RemoteLibraryEntry {
        val entry = libraryEntry(mediaId)
        return entry.copy(media = entry.media.copy(title = MediaTitle(romaji, english, native)), synonyms = synonyms)
    }

    private fun RemoteLibraryEntry.about(
        format: MediaFormat?,
        airing: MediaStatus?,
        year: Int?,
        genres: List<String>,
    ): RemoteLibraryEntry =
        copy(media = media.copy(format = format, status = airing, startYear = year, genres = genres))
}
