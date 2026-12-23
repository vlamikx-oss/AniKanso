// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingSource
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class CatalogueListTest {

    @Test
    fun aListWithinItsTtlIsNotFetched() = runListTest {
        open()
        scope.advanceTimeBy(TTL - 1.milliseconds)

        assertEquals(page(1), open())

        assertEquals(listOf(1), requests)
    }

    @Test
    fun aListPastItsTtlShowsWhileItIsFetchedInTheBackground() = runListTest {
        open()
        scope.advanceTimeBy(TTL)
        val answer = CompletableDeferred<Result<CataloguePage>>()
        answers[1] = { answer.await() }

        scope.showPaged(pager().flow) {
            runUntilIdle()
            assertEquals(page(1).take(40), items.map { it.media.id })
            assertIs<LoadState.Loading>(loadStates.mediator?.refresh)

            answer.complete(Result.success(mediaPage(listOf(900, 901), hasNextPage = false)))
            runUntilIdle()

            assertEquals(listOf(900, 901), items.map { it.media.id })
        }
    }

    @Test
    fun aForcedRefreshFetchesAListWithinItsTtl() = runListTest {
        open()
        answers[1] = { Result.success(mediaPage(listOf(900), hasNextPage = false)) }

        scope.showPaged(pager().flow) {
            runUntilIdle()
            assertEquals(listOf(1), requests)

            refresh()
            runUntilIdle()

            assertEquals(listOf(900), items.map { it.media.id })
        }
    }

    @Test
    fun aFailedRefreshKeepsTheList() = runListTest {
        open()
        val error = AppError.Network()
        answers[1] = { Result.failure(error) }
        val before = key()
        scope.advanceTimeBy(TTL)

        scope.showPaged(pager().flow) {
            runUntilIdle()

            assertEquals(page(1).take(40), items.map { it.media.id })
            assertSame(error, assertIs<LoadState.Error>(loadStates.mediator?.refresh).error)
        }
        assertEquals(before?.fetchedAt, key()?.fetchedAt)
    }

    @Test
    fun everyRefreshSaysHowItEnded() = runListTest {
        val ends = mutableListOf<Throwable?>()
        val error = AppError.Network()

        scope.showPaged(pager(onRefreshed = { ends += it }).flow) {
            runUntilIdle()
            assertEquals(listOf<Throwable?>(null), ends)

            answers[1] = { Result.failure(error) }
            refresh()
            runUntilIdle()
            assertEquals(listOf<Throwable?>(null, error), ends)

            // The next page isn't a refresh.
            scrollToEnd()
            runUntilIdle()
            assertEquals(2, ends.size)
        }
    }

    @Test
    fun aRefreshThatIsCancelledHasEndedToo() = runListTest {
        val ends = mutableListOf<Throwable?>()
        answers[1] = { awaitCancellation() }

        scope.showPaged(pager(onRefreshed = { ends += it }).flow) { runUntilIdle() }
        scope.testScheduler.advanceUntilIdle()

        assertEquals(listOf<Throwable?>(null), ends)
    }

    @Test
    fun aRefreshReplacesEveryPageAndTheKeyTogether() = runListTest {
        scope.showPaged(pager().flow) {
            runUntilIdle()
            scrollToEnd()
            runUntilIdle()
            assertEquals(page(1) + page(2), storedIds())

            scope.advanceTimeBy(1.hours)
            refresh()
            runUntilIdle()
        }

        // Page 2 is gone with the page 1 it followed, and comes next again.
        assertEquals(page(1), storedIds().take(CATALOGUE_PAGE_SIZE))
        assertEquals(TestStart + 1.hours, key()?.fetchedAt)
    }

    @Test
    fun aRefreshThatCannotBeStoredWholeChangesNothing() = runListTest {
        open()
        val before = key()
        database.failInserts()

        assertIs<Cached.Content<List<MediaCard>>>(row(force = true).first { it is Cached.Content && !it.refreshing })

        assertEquals(page(1), storedIds())
        assertEquals(before?.fetchedAt, key()?.fetchedAt)
    }

    @Test
    fun scrollingToTheEndAddsTheNextFifty() = runListTest {
        scope.showPaged(pager().flow) {
            runUntilIdle()
            assertEquals(page(1), storedIds())

            scrollToEnd()
            runUntilIdle()

            assertEquals(page(1) + page(2), storedIds())
        }
        assertEquals(listOf(1, 2), requests)
    }

    @Test
    fun theListEndsWhereAniListSaysSo() = runListTest {
        answers[2] = { Result.success(mediaPage(page(2), hasNextPage = false)) }

        assertEquals(page(1) + page(2), openAndScroll(times = 4))

        assertEquals(listOf(1, 2), requests)
        assertNull(key()?.nextPage)
    }

    @Test
    fun theListEndsAtItsOwnCap() = runListTest(maxItems = 100) {
        assertEquals(page(1) + page(2), openAndScroll(times = 4))

        assertEquals(listOf(1, 2), requests)
        assertNull(key()?.nextPage)
    }

    @Test
    fun theListEndsAtAniListsCap() = runListTest {
        open()
        // The last page AniList gives, of a list it says goes on.
        database.remoteKeyDao().upsert(checkNotNull(key()).copy(nextPage = 100))

        openAndScroll(times = 4)

        assertEquals(listOf(1, 100), requests)
        assertNull(key()?.nextPage)
    }

    @Test
    fun aCapIsWholePages() = runListTest {
        assertFailsWith<IllegalArgumentException> { list(maxItems = 60) }
    }

    @Test
    fun openingTheListStampsWhenItWasUsed() = runListTest {
        open()
        assertEquals(TestStart, key()?.lastUsedAt)

        scope.advanceTimeBy(1.hours)
        open()
        assertEquals(TestStart + 1.hours, key()?.lastUsedAt)

        scope.advanceTimeBy(1.hours)
        row().first()
        assertEquals(TestStart + 2.hours, key()?.lastUsedAt)
        assertEquals(TestStart, key()?.fetchedAt)
    }

    @Test
    fun aPageThatArrivesAfterTheListWasReplacedIsDropped() = runListTest {
        val late = CompletableDeferred<Result<CataloguePage>>()
        answers[2] = { late.await() }

        scope.showPaged(pager().flow) {
            runUntilIdle()
            scrollToEnd()
            runUntilIdle()
            scope.advanceTimeBy(1.hours)
            // A row on another screen refreshes the same list.
            row(force = true).first { it is Cached.Content && !it.refreshing }
            assertEquals(page(1), storedIds())

            late.complete(Result.success(mediaPage(listOf(900), hasNextPage = false)))
            answers.remove(2)
            runUntilIdle()
            // The dropped page was the last one, and the new list still goes on after its first.
            assertEquals(false, loadStates.append.endOfPaginationReached)
        }

        assertEquals(false, 900 in storedIds())
        assertEquals(page(1) + page(2), storedIds())
    }

    @Test
    fun anEmptyListThatIsCachedHasReachedItsEnd() = runListTest {
        answers[1] = { Result.success(mediaPage(emptyList(), hasNextPage = false)) }
        open()

        scope.showPaged(pager().flow) {
            runUntilIdle()
            assertEquals(true, loadStates.append.endOfPaginationReached)
        }

        assertEquals(listOf(1), requests)
    }

    @Test
    fun aRowShowsTheStartOfTheListAndFillsItsFirstPage() = runListTest {
        val answer = CompletableDeferred<Result<CataloguePage>>()
        answers[1] = { answer.await() }
        row(count = 15).test {
            assertEquals(Cached.Loading, awaitItem())
            answer.complete(Result.success(mediaPage(page(1))))
            var state = awaitItem()
            while (state !is Cached.Content || state.refreshing) state = awaitItem()
            assertEquals(page(1).take(15), state.value.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }

        // The whole list opens on the page the row fetched.
        assertEquals(page(1), open())
        assertEquals(listOf(1), requests)
    }

    @Test
    fun aRowSkipsAdultMediaAndStillFills() = runListTest {
        answers[1] = {
            val cards = page(1).map { card(it).copy(isAdult = it % 2 == 0) }
            Result.success(CataloguePage(cards.map { CatalogueItem.Media(it) }, hasNextPage = true))
        }
        open()

        val state = assertIs<Cached.Content<List<MediaCard>>>(row(count = 3).first())

        assertEquals(listOf(1, 3, 5), state.value.map { it.id })
    }

    @Test
    fun aListWithNothingInItIsEmptyAndNotFetchedAgain() = runListTest {
        answers[1] = { Result.success(CataloguePage(emptyList(), hasNextPage = false)) }

        row().first { it is Cached.Content && !it.refreshing }

        assertEquals(Cached.Content(emptyList(), refreshing = false), row().first())
        assertEquals(listOf(1), requests)
    }

    @Test
    fun peopleComeBackInOrderWithWhatBelongsToTheirPlace() = runListTest {
        // The same id is a character and a staff member.
        val people = listOf(PersonKind.STAFF, PersonKind.CHARACTER).map { PersonCard(it, 7, PersonName(full = "$it")) }
        answers[1] = {
            val items = people.map { CatalogueItem.Person(it, edge = "\"${it.kind}\"") }
            Result.success(CataloguePage(items, hasNextPage = false))
        }
        open()

        val stored = database.pagedListDao().people(LABEL).load(FirstLoad)

        val rows = assertIs<PagingSource.LoadResult.Page<Int, PagedPerson>>(stored).data
        assertEquals(people, rows.map { it.person.toCard() })
        assertEquals(listOf("\"STAFF\"", "\"CHARACTER\""), rows.map { it.edge })
        assertEquals(listOf(0, 1), rows.map { it.position })
    }

    private fun runListTest(maxItems: Int = 5_000, test: suspend ListTest.() -> Unit) = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        ListTest(this, database, maxItems).test()
        database.close()
    }

    /** One list on a server whose page n holds the media (n-1)*50+1 to n*50, unless [answers] says otherwise. */
    private class ListTest(val scope: TestScope, val database: AppDatabase, private val maxItems: Int) {
        private val clock = scope.testClock()
        val requests = mutableListOf<Int>()
        val answers = mutableMapOf<Int, suspend () -> Result<CataloguePage>>()

        fun list(maxItems: Int = this.maxItems) = CatalogueList(LABEL, TTL, database, clock, maxItems) { number ->
            requests += number
            answers[number]?.invoke() ?: Result.success(mediaPage(page(number)))
        }

        @OptIn(ExperimentalPagingApi::class)
        fun pager(onRefreshed: (Throwable?) -> Unit = {}) = Pager(
            config = CataloguePaging,
            remoteMediator = list().mediator(onRefreshed),
            pagingSourceFactory = { database.pagedListDao().media(LABEL, showAdult = false) },
        )

        fun row(count: Int = 15, force: Boolean = false) = list().firstMedia(count, showAdult = false, force = force)

        /** Opens the list, waits for what it loads and gives the ids that are cached then. */
        suspend fun open(): List<Int> = openAndScroll(times = 0)

        suspend fun openAndScroll(times: Int): List<Int> {
            scope.showPaged(pager().flow) {
                runUntilIdle()
                repeat(times) {
                    scrollToEnd()
                    runUntilIdle()
                }
            }
            return storedIds()
        }

        suspend fun key(): RemoteKeyEntity? = database.remoteKeyDao().remoteKey(LABEL)

        suspend fun storedIds(): List<Int> {
            val all = database.pagedListDao().media(LABEL, showAdult = true).load(FirstLoad)
            return assertIs<PagingSource.LoadResult.Page<Int, PagedMedia>>(all).data.map { it.media.id }
        }
    }

    private companion object {
        const val LABEL = "chart:ANIME:TRENDING|adult=0"
        val TTL = 12.hours
        val FirstLoad = PagingSource.LoadParams.Refresh<Int>(key = null, loadSize = 10_000, placeholdersEnabled = false)

        fun page(number: Int): List<Int> =
            ((number - 1) * CATALOGUE_PAGE_SIZE + 1..number * CATALOGUE_PAGE_SIZE).toList()

        fun card(id: Int) = emptyMedia.copy(id = id)

        fun mediaPage(ids: List<Int>, hasNextPage: Boolean = true) =
            CataloguePage(ids.map { CatalogueItem.Media(card(it)) }, hasNextPage)
    }
}

/** Makes every new item of a paged list fail to be stored, after what the same transaction did before it. */
private suspend fun AppDatabase.failInserts() = useWriterConnection { connection ->
    connection.executeSQL(
        "CREATE TRIGGER refuse BEFORE INSERT ON paged_list_item BEGIN SELECT RAISE(ABORT, 'refused'); END",
    )
}
