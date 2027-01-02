// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.database.ANILIST_LIST_CAP
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CATALOGUE_PAGE_SIZE
import dev.vlamikx.anikanso.core.database.InboxExtent
import dev.zacsweers.metro.Inject
import kotlin.time.Clock

/**
 * Fetches the Viewer's Inbox into the `notification` table (ADR-0075). [walk] adds what is new, and [fetchOlder] what
 * comes after the oldest item stored. A failure is an `AppError`.
 */
@Inject
internal class InboxFetch(
    private val remote: NotificationsRemoteDataSource,
    private val database: AppDatabase,
    private val clock: Clock,
) {
    private val dao = database.notificationDao()
    private val writeDao = database.notificationWriteDao()

    /**
     * Reads pages from the first one until it reaches what is stored, and then keeps the newest [KEPT] items. When
     * [maxPages] don't reach it, nothing tells what lies between, so the table starts over from those pages. It stores
     * them all at once, so a walk that fails changes nothing.
     *
     * Gives whether the last page it read is the last one there is.
     */
    suspend fun walk(viewerId: Int, lane: Lane, maxPages: Int = WALKED_PAGES): Result<Boolean> = catching {
        val newestStored = dao.extent().newestId
        val fetched = mutableListOf<FetchedInboxItem>()
        var ended = false
        for (number in 1..maxPages) {
            val page = remote.inbox(number, lane).getOrElse { return Result.failure(it) }
            fetched += page.items
            ended = !page.hasNext
            if (ended || page.items.reach(newestStored)) break
        }
        if (storeNewest(viewerId, fetched)) Result.success(ended) else Result.failure(AppError.Unknown())
    }

    /** Stores nothing and gives false when the Viewer logged out while AniList was answering. */
    private suspend fun storeNewest(viewerId: Int, fetched: List<FetchedInboxItem>): Boolean =
        database.withWriteTransaction {
            val isTheirs = database.viewerDao().id() == viewerId
            if (isTheirs) {
                // Asked again, because another fetch may have changed the table meanwhile.
                if (!fetched.reach(dao.extent().newestId)) writeDao.deleteAll()
                store(fetched)
                writeDao.keepNewest(KEPT)
                database.notificationStateWriteDao().setInboxFetchedAt(clock.now())
            }
            isTheirs
        }

    /** A [walk] of the first page alone, and whether the Inbox ends with it. A Guest has nothing to fetch. */
    suspend fun fetchNewest(lane: Lane): Result<Boolean> = catching {
        database.viewerDao().id()?.let { walk(it, lane, maxPages = 1) } ?: Result.success(true)
    }

    /**
     * Fetches the page after the items that are stored, or the first one while there are none. Gives whether the Inbox
     * ends with it. A Guest has nothing to fetch.
     */
    suspend fun fetchOlder(lane: Lane): Result<Boolean> = catching {
        val stored = stored()
        when {
            stored == null -> Result.success(true)
            stored.extent.count == 0 -> fetchNewest(lane)
            else -> fetchAfter(stored, stored.extent.count / CATALOGUE_PAGE_SIZE + 1, lane)
        }
    }

    private suspend fun fetchAfter(stored: Stored, number: Int, lane: Lane): Result<Boolean> {
        val page = remote.inbox(number, lane).getOrElse { return Result.failure(it) }
        val isNext = database.withWriteTransaction {
            (stored() == stored).also { isNext ->
                // A new item among them is for the next walk to find: the ones before it aren't here.
                if (isNext) store(page.items.filter { it.item.id <= (stored.extent.newestId ?: Int.MAX_VALUE) })
            }
        }
        // A walk or a logout changed the table meanwhile, and another page is its next now.
        if (!isNext) return fetchOlder(lane)
        val ended = !page.hasNext || number >= LAST_PAGE
        // New items on AniList move the older ones to later pages, so this page may have had only stored ones.
        val isOlder = page.items.any { it.item.id < (stored.extent.oldestId ?: Int.MAX_VALUE) }
        return if (ended || isOlder) Result.success(ended) else fetchAfter(stored, number + 1, lane)
    }

    /** Whose items are stored, and which. Null for a Guest. */
    private suspend fun stored(): Stored? = database.viewerDao().id()?.let { Stored(it, dao.extent()) }

    private data class Stored(val viewerId: Int, val extent: InboxExtent)

    private suspend fun store(fetched: List<FetchedInboxItem>) {
        database.catalogueDao().upsert(
            media = fetched.mapNotNull { it.media },
            people = fetched.mapNotNull { it.person },
        )
        writeDao.upsert(fetched.map { it.item })
    }

    private companion object {
        /** How far a Sync looks for what is stored. */
        const val WALKED_PAGES = 3

        /** How many items stay after a walk. */
        const val KEPT = 100

        const val LAST_PAGE = ANILIST_LIST_CAP / CATALOGUE_PAGE_SIZE
    }
}

/** Whether one of them is the item [newestStored], or older, should AniList have deleted that one. */
private fun List<FetchedInboxItem>.reach(newestStored: Int?): Boolean =
    newestStored != null && any { it.item.id <= newestStored }

/** What the database throws becomes an `AppError`. */
private inline fun <T> catching(block: () -> Result<T>): Result<T> =
    runSuspendCatching(block).getOrElse { Result.failure(AppError.Unknown(it)) }
