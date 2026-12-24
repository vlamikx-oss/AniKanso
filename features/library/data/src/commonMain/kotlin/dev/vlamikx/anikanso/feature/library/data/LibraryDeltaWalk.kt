// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.feature.library.data.LibraryRemoteDataSource.Companion.MAX_PAGES
import dev.zacsweers.metro.Inject
import kotlin.time.Instant

/**
 * Fetches the entries that changed since the last Sync, usually with one request. It can't see that an entry was
 * deleted: [LibraryFullFetch] does (ADR-0072).
 */
@Inject
internal class LibraryDeltaWalk(private val remote: LibraryRemoteDataSource, private val store: LibraryStore) {

    enum class End {
        /** The stored Library has every change. */
        CaughtUp,

        /** AniList gives no more pages, and there may be more changes. Only a full fetch gets them all. */
        TooManyChanges,
    }

    /**
     * Walks the Viewer's entries, the last changed first, until one that is older than the newest change [last] knows
     * of. One as old as that is read again: another entry may have changed in the same second.
     *
     * Each page is stored as it comes, and the newest change only with the last one, so a walk that stops halfway is
     * walked again from its start.
     */
    suspend fun run(viewerId: Int, last: LibrarySyncEntity, lane: Lane): Result<End> {
        var newest = last.newestUpdatedAt
        for (number in 1..MAX_PAGES) {
            val answersBefore = store.answerCount
            val page = remote.page(viewerId, number, lane).getOrElse { return Result.failure(it) }
            val changed = page.entries.takeWhile { !it.isOlderThan(last.newestUpdatedAt) }
            newest = listOfNotNull(newest, newestChange(changed)).maxOrNull()

            // On the deepest page, having no next one doesn't tell that there are no more entries.
            val isLast = changed.size < page.entries.size || (!page.hasNext && number < MAX_PAGES)
            val sync = last.copy(newestUpdatedAt = newest).takeIf { isLast }
            store.write(viewerId, changed.onePerMedia(), sync, answersBefore = answersBefore)
                .onFailure { return Result.failure(it) }
            if (isLast) return Result.success(End.CaughtUp)
        }
        return Result.success(End.TooManyChanges)
    }
}

/** An entry whose time AniList doesn't know is older than any it does: it comes after them all. */
private fun RemoteLibraryEntry.isOlderThan(marker: Instant?): Boolean =
    marker != null && entry.updatedAt.let { it == null || it < marker }
