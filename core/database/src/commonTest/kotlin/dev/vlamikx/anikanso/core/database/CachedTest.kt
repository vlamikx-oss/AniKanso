// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class CachedTest {

    private val old = emptyMedia.copy(episodes = 1)
    private val new = emptyMedia.copy(episodes = 2)

    @Test
    fun aMissingRowLoadsBehindASpinner() = runCacheTest {
        cachedMedia().test {
            assertEquals(Cached.Loading, awaitItem())

            answer(Result.success(new))

            assertEquals(Cached.Content(new, refreshing = false), awaitSettled())
            assertEquals(1, fetches)
        }
    }

    @Test
    fun aMissingRowThatCannotBeFetchedFails() = runCacheTest {
        val error = AppError.Network()
        cachedMedia().test {
            assertEquals(Cached.Loading, awaitItem())

            answer(Result.failure(error))

            assertEquals(Cached.Failed(error), awaitItem())
        }
    }

    @Test
    fun aFetchThatLeavesNothingToShowIsNotFound() = runCacheTest {
        // Adult content is off.
        cachedMedia().test {
            assertEquals(Cached.Loading, awaitItem())

            answer(Result.success(new.copy(isAdult = true)))

            assertIs<AppError.NotFound>(assertIs<Cached.Failed>(awaitItem()).failure)
        }
    }

    @Test
    fun aRowWithinItsTtlIsNotFetched() = runCacheTest {
        store(old)
        advanceTimeBy(TTL - 1.milliseconds)

        cachedMedia().test {
            assertEquals(Cached.Content(old, refreshing = false), awaitItem())
            scope.testScheduler.advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(0, fetches)
    }

    @Test
    fun aRowPastItsTtlShowsWhileItIsFetched() = runCacheTest {
        store(old)
        advanceTimeBy(TTL)

        cachedMedia().test {
            assertEquals(Cached.Content(old, refreshing = true), awaitItem())

            answer(Result.success(new))

            assertEquals(Cached.Content(new, refreshing = false), awaitSettled())
            assertEquals(1, fetches)
        }
    }

    @Test
    fun aFailureKeepsWhatIsShown() = runCacheTest {
        val error = AppError.Network()
        store(old)
        advanceTimeBy(TTL)

        cachedMedia().test {
            assertEquals(Cached.Content(old, refreshing = true), awaitItem())

            answer(Result.failure(error))

            assertEquals(Cached.Content(old, refreshing = false, failure = error), awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun forceFetchesAFreshRow() = runCacheTest {
        store(old)

        cachedMedia(force = true).test {
            assertEquals(Cached.Content(old, refreshing = true), awaitItem())

            answer(Result.success(new))

            assertEquals(Cached.Content(new, refreshing = false), awaitSettled())
        }
    }

    @Test
    fun aRowFetchedInTheFutureIsStale() = runCacheTest {
        store(old)
        fetchedAt = TestStart + 24.hours

        cachedMedia().test {
            assertEquals(Cached.Content(old, refreshing = true), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFreshRowStillFollowsLaterWrites() = runCacheTest {
        store(old)

        cachedMedia().test {
            assertEquals(Cached.Content(old, refreshing = false), awaitItem())

            store(new)

            assertEquals(Cached.Content(new, refreshing = false), awaitItem())
        }
    }

    @Test
    fun aRowDeletedWhileItShowsIsFetchedAgain() = runCacheTest {
        store(old)

        cachedMedia().test {
            assertEquals(Cached.Content(old, refreshing = false), awaitItem())

            // Hidden, as when adult content is turned off: the fetch brings nothing that may show.
            store(old.copy(isAdult = true))

            assertEquals(Cached.Loading, awaitItem())
            answer(Result.success(old.copy(isAdult = true)))
            assertIs<AppError.NotFound>(assertIs<Cached.Failed>(awaitItem()).failure)
            assertEquals(1, fetches)
        }
    }

    @Test
    fun aRowThatAnotherWriteBringsEndsAFailure() = runCacheTest {
        val error = AppError.Network()
        cachedMedia().test {
            assertEquals(Cached.Loading, awaitItem())
            answer(Result.failure(error))
            assertEquals(Cached.Failed(error), awaitItem())

            store(new)

            assertEquals(Cached.Content(new, refreshing = false), awaitItem())
            scope.testScheduler.advanceUntilIdle()
            expectNoEvents()
        }
    }

    private fun runCacheTest(test: suspend CacheTest.() -> Unit) = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        CacheTest(this, database.catalogueDao()).test()
        database.close()
    }

    /** A media row, with the time it was fetched kept next to it: no table with a `fetchedAt` exists yet. */
    private class CacheTest(val scope: TestScope, private val dao: CatalogueDao) {
        private val clock = scope.testClock()
        private val answers = CompletableDeferred<Result<MediaCard>>()
        var fetchedAt: Instant = TestStart
        var fetches = 0

        fun cachedMedia(force: Boolean = false): Flow<Cached<MediaCard>> = cached(
            row = dao.media(emptyMedia.id, showAdult = false).map { it?.toCard() },
            fetchedAt = { fetchedAt },
            ttl = TTL,
            clock = clock,
            force = force,
        ) {
            fetches++
            answers.await().map { store(it) }
        }

        suspend fun store(card: MediaCard) {
            fetchedAt = clock.now()
            dao.upsert(media = listOf(card))
        }

        /** What the server answers the one fetch with. */
        fun answer(result: Result<MediaCard>) {
            answers.complete(result)
        }

        fun advanceTimeBy(duration: Duration) = scope.advanceTimeBy(duration)

        /**
         * The state once the fetch is over. The new row and the end of the fetch reach the flow one after the other, so
         * a state between them may show, but never a spinner or a failure in place of content.
         */
        suspend fun ReceiveTurbine<Cached<MediaCard>>.awaitSettled(): Cached<MediaCard> {
            while (true) {
                val state = awaitItem()
                if (state is Cached.Content && !state.refreshing && state.value.episodes == 2) return state
                assertIs<Cached.Content<MediaCard>>(state)
            }
        }
    }

    private companion object {
        val TTL = 12.hours
    }
}
