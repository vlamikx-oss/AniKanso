// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.InboxItemType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.hours

/** How a Sync finds what is new in the Inbox (ADR-0075), on a real database. */
class InboxWalkTest {

    @Test
    fun theWalkStopsAtThePageThatReachesAStoredItem() = inboxTest {
        store(1..40)
        remote.enqueue(page(100 downTo 51))
        remote.enqueue(page(50 downTo 1))

        walk().getOrThrow()

        assertEquals(listOf(1, 2), pages)
        assertEquals((100 downTo 1).toList(), stored())
    }

    @Test
    fun aWalkWithNothingNewReadsOnePage() = inboxTest {
        store(1..50)
        remote.enqueue(page(50 downTo 1))

        walk().getOrThrow()

        assertEquals(listOf(1), pages)
        assertEquals((50 downTo 1).toList(), stored())
    }

    @Test
    fun theWalkWaitsInTheLaterLane() = inboxTest {
        remote.enqueue(page(1..1, hasNext = false))

        walk().getOrThrow()

        assertEquals(listOf(Lane.Later), remote.calls.map { it.lane })
    }

    @Test
    fun anItemOlderThanTheNewestStoredOneReachesItToo() = inboxTest {
        // AniList deleted 30, the newest one stored.
        store(listOf(30, 20))
        remote.enqueue(page(listOf(40, 20)))

        walk().getOrThrow()

        assertEquals(listOf(1), pages)
        assertEquals(listOf(40, 30, 20), stored())
    }

    @Test
    fun threePagesWithoutAStoredItemStartTheTableOver() = inboxTest {
        store(1..40)
        remote.enqueue(page(1_000 downTo 951))
        remote.enqueue(page(950 downTo 901))
        remote.enqueue(page(900 downTo 851))

        walk().getOrThrow()

        assertEquals(listOf(1, 2, 3), pages)
        assertEquals((1_000 downTo 901).toList(), stored())
    }

    @Test
    fun theFirstWalkFillsTheTableFromThreePagesAtMost() = inboxTest {
        remote.enqueue(page(1_000 downTo 951))
        remote.enqueue(page(950 downTo 901))
        remote.enqueue(page(900 downTo 851))

        walk().getOrThrow()

        assertEquals(listOf(1, 2, 3), pages)
        assertEquals((1_000 downTo 901).toList(), stored())
    }

    @Test
    fun theWalkEndsWhereTheInboxDoes() = inboxTest {
        remote.enqueue(page(70 downTo 21))
        remote.enqueue(page(20 downTo 1, hasNext = false))

        walk().getOrThrow()

        assertEquals(listOf(1, 2), pages)
        assertEquals((70 downTo 1).toList(), stored())
    }

    @Test
    fun anInboxThatAniListEmptiedIsEmptyHereToo() = inboxTest {
        store(1..3)
        remote.enqueue(page(emptyList(), hasNext = false))

        walk().getOrThrow()

        assertEquals(emptyList(), stored())
    }

    @Test
    fun theWalkKeepsTheNewestHundred() = inboxTest {
        // Someone had loaded older pages.
        store(1..230)
        remote.enqueue(page(235 downTo 186))

        walk().getOrThrow()

        assertEquals((235 downTo 136).toList(), stored())
    }

    @Test
    fun anItemThatMovedToTheNextPageMeanwhileIsThereOnce() = inboxTest {
        remote.enqueue(page(listOf(3, 2)))
        remote.enqueue(page(listOf(2, 1), hasNext = false))

        walk().getOrThrow()

        assertEquals(listOf(3, 2, 1), stored())
    }

    @Test
    fun aWalkThatFailsHalfwayChangesNothing() = inboxTest {
        store(1..40)
        val error = AppError.Network()
        remote.enqueue(page(1_000 downTo 951))
        remote.enqueue(Result.failure(error))

        assertSame(error, walk().exceptionOrNull())

        assertEquals((40 downTo 1).toList(), stored())
        assertNull(state()?.inboxFetchedAt)
    }

    @Test
    fun theFetchIsDatedAndWhatTheViewerWasToldStays() = inboxTest {
        val before = state()
        delay(2.hours)
        remote.enqueue(page(1..1, hasNext = false))

        walk().getOrThrow()

        assertEquals(before?.copy(inboxFetchedAt = TestStart + 2.hours), state())
    }

    @Test
    fun theCardsGoToTheCatalogue() = inboxTest {
        val staff = PersonCard(PersonKind.STAFF, id = 5, name = PersonName(full = "Staff"))
        val aboutStaff = item(2).copy(type = InboxItemType.STAFF_SUBMISSION_UPDATE, mediaId = null, staffId = 5)
        val items = listOf(FetchedInboxItem(aboutStaff, person = staff), FetchedInboxItem(item(1), media = card(1)))
        remote.enqueue(Result.success(InboxPage(items, hasNext = false)))

        walk().getOrThrow()

        assertEquals(items.map { it.item }, storedItems())
        assertEquals(card(1), database.catalogueDao().media(1, showAdult = false).first()?.toCard())
        assertEquals(staff, database.catalogueDao().person(PersonKind.STAFF, 5).first()?.toCard())
    }

    @Test
    fun nothingIsStoredOnceTheViewerLoggedOut() = inboxTest {
        remote.enqueue {
            database.sessionDataDao().wipe()
            page(1..1, hasNext = false)
        }

        assertIs<AppError.Unknown>(walk().exceptionOrNull())

        assertEquals(emptyList(), stored())
        assertNull(state())
        assertNull(database.catalogueDao().media(1, showAdult = true).first())
    }
}
