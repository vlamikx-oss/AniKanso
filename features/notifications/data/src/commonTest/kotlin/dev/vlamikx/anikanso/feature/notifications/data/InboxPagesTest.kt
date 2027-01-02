// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import androidx.paging.LoadState
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.NotificationEntity
import dev.vlamikx.anikanso.core.testing.PagedList
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.showPaged
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** How the Inbox goes on past the items that a Sync keeps, in a real list on a real database (ADR-0054). */
class InboxPagesTest {

    @Test
    fun openingTheInboxFetchesNothing() = inboxTest {
        store(1..100)

        show { assertEquals(100, items.first().id) }

        assertEquals(emptyList(), pages)
    }

    @Test
    fun theEndOfTheStoredItemsLoadsThePageAfterThem() = inboxTest {
        store(101..200)
        remote.enqueue(page(100 downTo 51))
        remote.enqueue(page(50 downTo 1, hasNext = false))

        show {
            scrollThroughAll()

            assertEquals(1, items.last().id)
            assertEquals(true, loadStates.mediator?.append?.endOfPaginationReached)
        }

        assertEquals((200 downTo 1).toList(), stored())
        assertEquals(listOf(3, 4), pages)
        assertEquals(setOf(Lane.Now), remote.calls.map { it.lane }.toSet())
    }

    @Test
    fun aCountThatIsNoWholePageAsksForThePageItEndsIn() = inboxTest {
        store(41..160)
        remote.enqueue(page(60 downTo 11, hasNext = false))

        assertEquals(true, fetchOlder())

        assertEquals(listOf(3), pages)
        assertEquals((160 downTo 11).toList(), stored())
    }

    @Test
    fun aPageThatNewItemsFilledWithStoredOnesIsFollowedByTheNext() = inboxTest {
        store(1_001..1_100)
        // 50 new items came on AniList, so the third page is what was the second one.
        remote.enqueue(page(1_050 downTo 1_001))
        remote.enqueue(page(1_000 downTo 951))

        assertEquals(false, fetchOlder())

        assertEquals(listOf(3, 4), pages)
        assertEquals((1_100 downTo 951).toList(), stored())
    }

    @Test
    fun newItemsOnAnOlderPageAreLeftToTheNextWalk() = inboxTest {
        store(101..200)
        remote.enqueue(page((220 downTo 211) + (200 downTo 161)))
        remote.enqueue(page(160 downTo 100))

        assertEquals(false, fetchOlder())

        assertEquals((200 downTo 100).toList(), stored())
    }

    @Test
    fun aPageThatArrivesAfterATrimIsAskedForAgain() = inboxTest {
        store(101..300)
        remote.enqueue {
            database.notificationWriteDao().keepNewest(100)
            page(100 downTo 51)
        }
        remote.enqueue(page(200 downTo 151))

        assertEquals(false, fetchOlder())

        assertEquals(listOf(5, 3), pages)
        assertEquals((300 downTo 151).toList(), stored())
    }

    @Test
    fun anOlderPageDoesNotCountAsAFetchOfTheNewestItems() = inboxTest {
        store(101..200)
        remote.enqueue(page(100 downTo 51))

        assertEquals(false, fetchOlder())

        assertNull(state()?.inboxFetchedAt)
    }

    @Test
    fun anEmptyTableLoadsTheFirstPage() = inboxTest {
        remote.enqueue(page(3 downTo 1, hasNext = false))

        show { assertEquals(listOf(3, 2, 1), items.map { it.id }) }

        assertEquals(listOf(1), pages)
        assertEquals(TestStart, state()?.inboxFetchedAt)
    }

    @Test
    fun theOlderItemsComeAgainAfterASyncDroppedThem() = inboxTest {
        store(1..130)
        // The list is read to its end, which Paging remembers.
        remote.enqueue(page(30 downTo 1, hasNext = false))
        show {
            scrollThroughAll()
            assertEquals(listOf(3), pages)

            remote.enqueue(page(130 downTo 81))
            walkThrough()
            runUntilIdle()
            assertEquals((130 downTo 31).toList(), stored())

            remote.enqueue(page(30 downTo 1, hasNext = false))
            scrollThroughAll()
        }

        assertEquals(listOf(3, 1, 3), pages)
        assertEquals((130 downTo 1).toList(), stored())
    }

    @Test
    fun aRefreshFetchesTheFirstPage() = inboxTest {
        store(1..100)
        remote.enqueue(page(110 downTo 61))

        show {
            refresh()
            runUntilIdle()

            assertEquals(110, items.first().id)
        }

        assertEquals(listOf(1), pages)
        assertEquals((110 downTo 11).toList(), stored())
    }

    @Test
    fun aPageThatFailsIsAskedForAgainOnRetry() = inboxTest {
        store(1_001..1_060)
        val error = AppError.Network()
        remote.enqueue(Result.failure(error))
        remote.enqueue(page(1_010 downTo 990, hasNext = false))

        show {
            scrollThroughAll()
            assertEquals(error, assertIs<LoadState.Error>(loadStates.mediator?.append).error)
            assertEquals(60, items.size)

            retry()
            runUntilIdle()
        }

        assertEquals(listOf(2, 2), pages)
        assertEquals((1_060 downTo 990).toList(), stored())
    }

    @Test
    fun aGuestHasNothingToLoad() = inboxTest {
        database.sessionDataDao().wipe()

        show { assertEquals(emptyList(), items) }

        assertEquals(emptyList(), pages)
    }

    /** Shows the Inbox as a screen does, and runs [test] once it is there. */
    private suspend fun InboxTest.show(test: suspend PagedList<NotificationEntity>.() -> Unit) =
        scope.showPaged(InboxPages(database, inbox).newestFirst()) {
            runUntilIdle()
            test()
        }

    /** Scrolls to the end often enough to pass everything. After a change Paging has only some of the items again. */
    private fun PagedList<NotificationEntity>.scrollThroughAll() = repeat(SCROLLS) {
        scrollToEnd()
        runUntilIdle()
    }

    private companion object {
        const val SCROLLS = 15
    }
}
