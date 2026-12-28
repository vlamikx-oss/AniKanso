// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaCard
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
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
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
    fun aListOfLowerPagesEndsAtItsOwnCap() = runListTest(maxItems = 75, pageSize = NESTED_PAGE_SIZE) {
        val pages = (1..3).map { number -> List(NESTED_PAGE_SIZE) { number * 100 + it } }
        for ((index, ids) in pages.withIndex()) answers[index + 1] = { Result.success(mediaPage(ids)) }

        assertEquals(pages.flatten(), openAndScroll(times = 5))

        assertEquals(listOf(1, 2, 3), requests)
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
    fun mediaThatAreAllOnOnePageNeverLookLikeNone() = runListTest {
        answers[1] = { Result.success(mediaPage(listOf(1, 2), hasNextPage = false)) }

        assertEquals(listOf(Look.Waiting, Look.Items), looksOf(latePager().flow))

        // Whether that was all is asked of the device alone.
        assertEquals(listOf(1), requests)
    }

    @Test
    fun peopleThatAreAllOnOnePageNeverLookLikeNone() = runListTest {
        val person = PersonCard(PersonKind.STAFF, 7, PersonName(full = "Someone"))
        answers[1] = { Result.success(CataloguePage(listOf(CatalogueItem.Person(person)), hasNextPage = false)) }

        assertEquals(listOf(Look.Waiting, Look.Items), looksOf(latePeoplePager().flow))

        assertEquals(listOf(1), requests)
    }

    @Test
    fun aListLooksLikeNoneOnceItWasFetchedAndHasNothing() = runListTest {
        answers[1] = { Result.success(mediaPage(emptyList(), hasNextPage = false)) }

        assertEquals(listOf(Look.Waiting, Look.None), looksOf(latePager().flow))

        assertEquals(listOf(1), requests)
    }

    /** AniList is asked for none, but may answer with one all the same. The list must not wait for it for ever. */
    @Test
    fun aListOfHiddenAdultMediaLooksLikeNone() = runListTest {
        val hidden = CatalogueItem.Media(card(1).copy(isAdult = true))
        answers[1] = { Result.success(CataloguePage(listOf(hidden), hasNextPage = false)) }

        assertEquals(listOf(Look.Waiting, Look.None), looksOf(latePager().flow))
        // Nor when it is opened again from the device.
        assertEquals(Look.None, looksOf(latePager().flow).last())

        assertEquals(listOf(1), requests)
    }

    @Test
    fun aListThatStartsWithHiddenMediaGoesOnToTheFirstToShow() = runListTest {
        answers[1] = { Result.success(hiddenPage(1)) }
        answers[2] = { Result.success(hiddenPage(2)) }
        answers[3] = { Result.success(mediaPage(listOf(3), hasNextPage = false)) }

        assertEquals(listOf(Look.Waiting, Look.Items), looksOf(latePager().flow))

        assertEquals(listOf(1, 2, 3), requests)
    }

    /** Such as one whose first page came with the page of its title. */
    @Test
    fun aStoredStartOfHiddenMediaGoesOnWhenTheListIsOpened() = runListTest {
        answers[1] = { Result.success(hiddenPage(1)) }
        answers[2] = { Result.success(mediaPage(listOf(2), hasNextPage = false)) }
        row().first { it is Cached.Content }
        assertEquals(listOf(1), requests)

        assertEquals(Look.Items, looksOf(latePager().flow).last())

        assertEquals(listOf(1, 1, 2), requests)
    }

    @Test
    fun aListThatOnlyHasHiddenMediaGivesUpForGood() = runListTest {
        repeat(10) { answers[it + 1] = { Result.success(hiddenPage(it + 1)) } }

        assertEquals(listOf(Look.Waiting, Look.None), looksOf(latePager().flow))
        assertEquals(listOf(1, 2, 3, 4), requests)

        // Opening it again asks for nothing.
        assertEquals(Look.None, looksOf(latePager().flow).last())
        assertEquals(listOf(1, 2, 3, 4), requests)
    }

    @Test
    fun aListThatFailsBehindItsHiddenMediaSaysSoAndRetries() = runListTest {
        answers[1] = { Result.success(hiddenPage(1)) }
        answers[2] = { Result.failure(AppError.Network()) }

        scope.showPaged(latePager().flow) {
            runUntilIdle()
            assertEquals(Look.Failed, look())

            answers[2] = { Result.success(mediaPage(listOf(3), hasNextPage = false)) }
            refresh()
            runUntilIdle()
            assertEquals(Look.Items, look())
        }
    }

    @Test
    fun aListThatCouldNotBeFetchedNeverLooksLikeNone() = runListTest {
        answers[1] = { Result.failure(AppError.Network()) }

        assertEquals(listOf(Look.Waiting, Look.Failed), looksOf(latePager().flow))
    }

    @Test
    fun aStoredListThatARefreshFindsEmptyEndsUpAsNone() = runListTest {
        answers[1] = { Result.success(mediaPage(listOf(1, 2), hasNextPage = false)) }
        open()
        answers[1] = { Result.success(mediaPage(emptyList(), hasNextPage = false)) }

        scope.showPaged(latePager().flow) {
            runUntilIdle()
            assertEquals(Look.Items, look())

            refresh()
            runUntilIdle()

            assertEquals(Look.None, look())
        }
        assertEquals(listOf(1, 1), requests)
    }

    @Test
    fun aListOnOnePageEndsWithoutAnotherRequest() = runListTest {
        answers[1] = { Result.success(mediaPage(listOf(1, 2), hasNextPage = false)) }

        scope.showPaged(latePager().flow) {
            runUntilIdle()
            assertEquals(LoadState.NotLoading(endOfPaginationReached = true), loadStates.append)

            // The new list takes the place of the items that are there.
            refresh()
            runUntilIdle()
            assertEquals(listOf(1, 2), items.map { it.media.id })
            assertEquals(LoadState.NotLoading(endOfPaginationReached = true), loadStates.append)
        }
        assertEquals(listOf(1, 1), requests)
    }

    /**
     * When Room is quick, Paging may take the request for the page after the new items for one that still runs, and never
     * hear that they were all. The screen is the same, as long as nothing goes on loading.
     */
    @Test
    fun aListOnOnePageIsNotLoadingForEverWhenRoomIsQuick() = runListTest {
        answers[1] = { Result.success(mediaPage(listOf(1, 2), hasNextPage = false)) }

        scope.showPaged(pager().flow) {
            runUntilIdle()
            scrollToEnd()
            runUntilIdle()

            assertEquals(listOf(1, 2), items.map { it.media.id })
            assertIs<LoadState.NotLoading>(loadStates.refresh)
            assertIs<LoadState.NotLoading>(loadStates.append)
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

    @Test
    fun whatAPageRepeatsIsMergedWhereItCameFirst() = runListTest {
        answers[1] = { Result.success(mergedPage(1 to "a", 2 to "b", 1 to "c", hasNextPage = true)) }
        answers[2] = { Result.success(mergedPage(3 to "d", 2 to "e", 3 to "f", 4 to "g", hasNextPage = false)) }

        openAndScroll(times = 2)

        val rows = storedRows()
        assertEquals(listOf(1 to "ac", 2 to "be", 3 to "df", 4 to "g"), rows.map { it.media.id to it.edge })
        assertEquals(listOf(0, 1, 2, 3), rows.map { it.position })
    }

    /** Such as those of a film a year with the same character. */
    @Test
    fun aPageThatOnlyRepeatsDoesNotEndTheList() = runListTest {
        val first = (1..NESTED_PAGE_SIZE).map { it to "a" }.toTypedArray()
        answers[1] = { Result.success(mergedPage(*first, hasNextPage = true, merge = { kept, _ -> kept })) }
        answers[2] = answers.getValue(1)
        answers[3] = answers.getValue(1)
        answers[4] = { Result.success(mergedPage(99 to "a", hasNextPage = false)) }

        scope.showPaged(pager().flow) {
            runUntilIdle()
            scrollToEnd()
            runUntilIdle()
            assertEquals(99, items.last().media.id)
        }

        assertEquals(listOf(1, 2, 3, 4), requests)
    }

    /** Such as a page of which a Feature leaves everything out. */
    @Test
    fun anEmptyPageDoesNotEndTheList() = runListTest {
        val empty = CataloguePage(emptyList(), hasNextPage = true)
        answers[2] = { Result.success(empty) }
        answers[3] = { Result.success(empty) }
        answers[4] = { Result.success(mediaPage(listOf(999), hasNextPage = false)) }

        assertEquals(page(1) + 999, openAndScroll(times = 1))
        assertEquals(listOf(1, 2, 3, 4), requests)
    }

    @Test
    fun aListWhoseFirstPageIsEmptyMayStillHaveItems() = runListTest {
        val mayHaveItems = database.mayHaveItems(LABEL)
        assertEquals(false, mayHaveItems.first())

        answers[1] = { Result.success(CataloguePage(emptyList(), hasNextPage = true)) }
        row().first { it is Cached.Content && !it.refreshing }
        assertEquals(true, mayHaveItems.first())

        for (number in 2..4) answers[number] = answers.getValue(1)
        open()
        assertEquals(false, mayHaveItems.first())
    }

    private fun runListTest(
        maxItems: Int = 5_000,
        pageSize: Int = CATALOGUE_PAGE_SIZE,
        test: suspend ListTest.() -> Unit,
    ) = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        ListTest(this, database, maxItems, pageSize).test()
        database.close()
    }

    /** One list on a server whose page n holds the media (n-1)*50+1 to n*50, unless [answers] says otherwise. */
    private class ListTest(
        val scope: TestScope,
        val database: AppDatabase,
        private val maxItems: Int,
        private val pageSize: Int,
    ) {
        private val clock = scope.testClock()
        val requests = mutableListOf<Int>()
        val answers = mutableMapOf<Int, suspend () -> Result<CataloguePage>>()

        fun list(maxItems: Int = this.maxItems) =
            CatalogueList(LABEL, TTL, database, clock, maxItems, pageSize) { number ->
                requests += number
                answers[number]?.invoke() ?: Result.success(mediaPage(page(number)))
            }

        @OptIn(ExperimentalPagingApi::class)
        fun pager(onRefreshed: (Throwable?) -> Unit = {}) = Pager(
            config = CataloguePaging,
            remoteMediator = list().mediator(onRefreshed),
            pagingSourceFactory = { database.pagedListDao().media(LABEL, showAdult = false) },
        )

        /** A [pager] that Room tells late of new items, as it may on a device: after the refresh that stored them. */
        @OptIn(ExperimentalPagingApi::class)
        fun latePager() = Pager(
            config = CataloguePaging,
            remoteMediator = list().mediator(),
            pagingSourceFactory = { LateSource(database.pagedListDao().media(LABEL, showAdult = false), scope) },
        )

        @OptIn(ExperimentalPagingApi::class)
        fun latePeoplePager() = Pager(
            config = CataloguePaging,
            remoteMediator = list().mediator(),
            pagingSourceFactory = { LateSource(database.pagedListDao().people(LABEL), scope) },
        )

        /** Everything the screen of [list] would show until it is settled, seen after each step of the scheduler. */
        suspend fun <T : Any> looksOf(list: Flow<PagingData<T>>): List<Look> {
            val looks = mutableListOf<Look>()
            scope.showPaged(list) {
                repeat(STEPS_TO_SETTLE) {
                    if (look() != looks.lastOrNull()) looks += look()
                    yield()
                }
            }
            return looks
        }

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

        suspend fun storedIds(): List<Int> = storedRows().map { it.media.id }

        suspend fun storedRows(): List<PagedMedia> {
            val all = database.pagedListDao().media(LABEL, showAdult = true).load(FirstLoad)
            return assertIs<PagingSource.LoadResult.Page<Int, PagedMedia>>(all).data
        }
    }

    private companion object {
        const val LABEL = "chart:ANIME:TRENDING|adult=0"
        val TTL = 12.hours
        val FirstLoad = PagingSource.LoadParams.Refresh<Int>(key = null, loadSize = 10_000, placeholdersEnabled = false)

        fun page(number: Int): List<Int> =
            ((number - 1) * CATALOGUE_PAGE_SIZE + 1..number * CATALOGUE_PAGE_SIZE).toList()

        fun card(id: Int) = emptyMedia.copy(id = id)

        fun hiddenPage(number: Int) =
            CataloguePage(listOf(CatalogueItem.Media(card(number).copy(isAdult = true))), hasNextPage = true)

        /** Media by their ids, each with its edge. Those of a repeated one are joined, unless [merge] does something else. */
        fun mergedPage(
            vararg media: Pair<Int, String>,
            hasNextPage: Boolean,
            merge: EdgeMerge = EdgeMerge { kept, repeated -> kept + repeated },
        ) = CataloguePage(
            items = media.map { (id, edge) -> CatalogueItem.Media(card(id), edge) },
            hasNextPage = hasNextPage,
            mergeEdges = merge,
        )

        fun mediaPage(ids: List<Int>, hasNextPage: Boolean = true) =
            CataloguePage(ids.map { CatalogueItem.Media(card(it)) }, hasNextPage)
    }
}

/** Gives what [room] does, but hears of a change in the database only some steps of the scheduler later. */
private class LateSource<T : Any>(private val room: PagingSource<Int, T>, scope: TestScope) : PagingSource<Int, T>() {
    init {
        room.registerInvalidatedCallback {
            scope.launch {
                repeat(STEPS_TOO_LATE) { yield() }
                invalidate()
            }
        }
        registerInvalidatedCallback { room.invalidate() }
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> = room.load(params)

    override fun getRefreshKey(state: PagingState<Int, T>): Int? = room.getRefreshKey(state)
}

/** What a screen makes of a paged list. */
private enum class Look { Waiting, Items, None, Failed }

/** As a screen tells it: a list has nothing in it once it isn't loading, has ended and shows no items. */
private fun PagedList<*>.look(): Look = when {
    items.isNotEmpty() -> Look.Items
    loadStates.refresh is LoadState.Error -> Look.Failed
    loadStates.refresh is LoadState.NotLoading && loadStates.append.endOfPaginationReached -> Look.None
    else -> Look.Waiting
}

/** More steps than a refresh takes to end after it stored its page. */
private const val STEPS_TOO_LATE = 100

/** More steps than a list takes to be fetched and shown on the test's dispatcher. */
private const val STEPS_TO_SETTLE = 1_000

/** Makes every new item of a paged list fail to be stored, after what the same transaction did before it. */
private suspend fun AppDatabase.failInserts() = useWriterConnection { connection ->
    connection.executeSQL(
        "CREATE TRIGGER refuse BEFORE INSERT ON paged_list_item BEGIN SELECT RAISE(ABORT, 'refused'); END",
    )
}
