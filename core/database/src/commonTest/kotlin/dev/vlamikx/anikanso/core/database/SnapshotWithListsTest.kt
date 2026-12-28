// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.testing.PagedList
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.serializer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class SnapshotWithListsTest {

    @Test
    fun oneFetchFillsTheSnapshotAndTheStartOfItsList() = runPageTest {
        open()

        assertEquals(SnapshotState("facts", Cached.Content(Unit, refreshing = false)), open())
        assertEquals(1, fetches)
        assertEquals(
            RemoteKeyEntity(LABEL, nextPage = 2, TestStart, TestStart),
            database.remoteKeyDao().remoteKey(LABEL),
        )
        assertEquals(person, database.catalogueDao().person(person.kind, person.id).first()?.toCard())
    }

    @Test
    fun itIsFetchedAgainPastItsTtl() = runPageTest {
        open()
        scope.advanceTimeBy(TTL - 1.milliseconds)
        open()
        assertEquals(1, fetches)

        scope.advanceTimeBy(1.milliseconds)
        open()
        assertEquals(2, fetches)
    }

    @Test
    fun theSnapshotShowsWhileAListOfItIsMissing() = runPageTest {
        open()
        val answer = CompletableDeferred<Result<FetchedPageParts<String>>>()

        page().state(listOf("other")) { answer.await() }.test {
            assertEquals(SnapshotState("facts", Cached.Loading), awaitItem())

            val offline = AppError.Network()
            answer.complete(Result.failure(offline))
            assertEquals(SnapshotState("facts", Cached.Failed(offline)), awaitItem())
        }
    }

    @Test
    fun aFailedRefreshKeepsEverything() = runPageTest {
        open()
        val offline = AppError.Network()

        val after = page().state(listOf(LABEL), force = true) {
            Result.failure(offline)
        }.first { !it.whole.isRunning() }

        assertEquals(SnapshotState("facts", Cached.Content(Unit, refreshing = false, offline)), after)
    }

    @Test
    fun theListGoesOnAfterTheStartHoweverOldThatIs() = runPageTest {
        open()
        scope.advanceTimeBy(TTL)

        showList {
            assertEquals((0..29).toList(), items.map { it.media.id })
        }
        assertEquals(listOf(2), listPages)
    }

    @Test
    fun theListWaitsForItsStart() = runPageTest {
        showList {
            assertEquals(emptyList(), items)

            open()
            runUntilIdle()
            assertEquals((0..29).toList(), items.map { it.media.id })
        }
        assertEquals(listOf(2), listPages)
    }

    /** Paging alone would believe that the new list ends where the old one did. */
    @Test
    fun aListThatHadEndedGoesOnAfterARefresh() = runPageTest {
        open()
        showList {
            assertEquals(30, items.size)

            scope.advanceTimeBy(1.days)
            page().state(listOf(LABEL), force = true) { fetched(first = 100) }.first { !it.whole.isRunning() }
            runUntilIdle()

            assertEquals((100..124) + (25..29), items.map { it.media.id })
        }
        assertEquals(listOf(2, 2), listPages)
    }

    @Test
    fun aStartOfHiddenMediaIsSkippedWithoutFetchingItAgain() = runPageTest {
        isAdult = true
        open()

        showList {
            assertEquals((25..29).toList(), items.map { it.media.id })
        }
        assertEquals(listOf(2), listPages)
    }

    private fun runPageTest(test: suspend PageTest.() -> Unit): TestResult = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        PageTest(this, database).test()
        database.close()
    }

    private class PageTest(val scope: TestScope, val database: AppDatabase) {
        private val clock = scope.testClock()
        var fetches = 0
        var isAdult = false
        val listPages = mutableListOf<Int>()

        fun page() = SnapshotWithLists(
            key = "character:1",
            serializer = String.serializer(),
            ttl = TTL,
            database = database,
            clock = clock,
            dispatchers = TestDispatcherProvider(StandardTestDispatcher(scope.testScheduler)),
        )

        /** Opens the page and gives what it shows once nothing is fetched any more. */
        suspend fun open(): SnapshotState<String> = page().state(listOf(LABEL)) {
            fetches++
            fetched(first = 0)
        }.first { it.value != null && !it.whole.isRunning() }

        fun fetched(first: Int): Result<FetchedPageParts<String>> {
            val start = CataloguePage((first..first + 24).map { media(it, isAdult) }, hasNextPage = true)
            return Result.success(FetchedPageParts("facts", mapOf(LABEL to start), listOf(person)))
        }

        suspend fun showList(test: suspend PagedList<PagedMedia>.() -> Unit) {
            val list = CatalogueList(LABEL, TTL, database, clock, pageSize = 25, startsStored = true) {
                listPages += it
                Result.success(CataloguePage((25..29).map { id -> media(id) }, hasNextPage = false))
            }
            val pages = list.pagesOnceStored { database.pagedListDao().media(LABEL, showAdult = false) }
            scope.showPaged(pages) {
                runUntilIdle()
                test()
            }
        }
    }
}

private fun Cached<Unit>.isRunning(): Boolean = this is Cached.Loading || (this is Cached.Content && refreshing)

private const val LABEL = "character:1:media"
private val TTL = 7.days
private val person = PersonCard(PersonKind.CHARACTER, 1, PersonName(first = "Mia"))

private fun media(id: Int, isAdult: Boolean = false) = CatalogueItem.Media(
    MediaCard(
        id = id,
        type = MediaType.ANIME,
        format = null,
        status = null,
        isAdult = isAdult,
        title = MediaTitle(romaji = "Title $id", english = null, native = null),
        cover = MediaCover(null, null, null, null),
        episodes = null,
        chapters = null,
        volumes = null,
        startYear = null,
        weightedScore = null,
        genres = emptyList(),
        nextAiringEpisode = null,
    ),
)
