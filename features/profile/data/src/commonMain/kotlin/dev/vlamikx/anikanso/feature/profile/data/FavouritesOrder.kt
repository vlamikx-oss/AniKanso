// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.zacsweers.metro.Inject
import kotlin.time.Clock
import kotlin.time.Instant

/** Puts the Favourites of a kind in the order the Viewer wants, here at once and then on AniList. */
@Inject
internal class FavouritesOrder(
    private val remote: ProfileRemoteDataSource,
    private val changes: FavouriteChanges,
    private val tapped: TappedHearts,
    private val database: AppDatabase,
    private val clock: Clock,
) {

    /**
     * Saves the [order] of the ids of a [kind]. Those of the kind that it lacks stay in their places, such as the adult
     * ones that the Viewer doesn't see. AniList gets the whole kind.
     */
    suspend fun save(kind: FavouriteKind, order: List<Int>): Result<Unit> = changes.finish {
        // At once, whatever AniList is still asked.
        val first = database.withWriteTransaction {
            database.viewerDao().id()?.let { Saving(it, kind, order, before = arrange(kind, order)) }
        }
        if (first == null) Result.failure(AppError.Unauthorized()) else changes.oneAtATime { send(first) }
    }

    private suspend fun send(first: Saving): Result<Unit> {
        val (viewerId, kind, order) = first
        var before = first.before
        val whole: List<Int>? = database.withWriteTransaction {
            if (database.viewerDao().id() == viewerId) {
                // What AniList answered meanwhile has an order of its own.
                if (!isStoredAs(kind, order)) before = arrange(kind, order)
                database.favouriteDao().ids(kind)
            } else {
                null
            }
        }
        if (whole == null) return Result.failure(AppError.Unauthorized())

        val result = remote.reorderFavourites(kind, whole, Lane.Now)
        database.withWriteTransaction {
            when {
                // Nothing of a Viewer who has logged out is stored any more.
                database.viewerDao().id() != viewerId -> Unit
                result.isSuccess -> keep(kind, order)
                // Another order came from AniList during the request, and it is newer than the one before.
                isStoredAs(kind, order) -> arrange(kind, before)
            }
        }
        return result
    }

    /** AniList has the [order] as of now, so a fetch that began sooner mustn't bring the old one back. */
    private suspend fun keep(kind: FavouriteKind, order: List<Int>) {
        val wasFetched = database.favouriteDao().syncs().any { it.kind == kind }
        arrange(kind, order, fetchedAt = if (wasFetched) clock.now() else null)
    }

    /** Stores the [kind] in this [order], and gives the one it had. */
    private suspend fun arrange(kind: FavouriteKind, order: List<Int>, fetchedAt: Instant? = null): List<Int> {
        val before = database.favouriteDao().ids(kind)
        database.favouriteWriteDao().replace(kind, before.arrangedAs(order), fetchedAt)
        tapped.arrange(kind, order)
        return before
    }

    private suspend fun isStoredAs(kind: FavouriteKind, order: List<Int>): Boolean {
        val stored = database.favouriteDao().ids(kind)
        return stored == stored.arrangedAs(order)
    }

    /** Whose [order] of a [kind] is being saved, and the one [before] it. */
    private data class Saving(
        val viewerId: Int,
        val kind: FavouriteKind,
        val order: List<Int>,
        val before: List<Int>,
    )
}

/** These ids with the ones that the [order] has as it has them, each in the place of another. The others stay in theirs. */
internal fun List<Int>.arrangedAs(order: List<Int>): List<Int> {
    val moving = intersect(order.toSet())
    val next = order.filter { it in moving }.iterator()
    return map { if (it in moving) next.next() else it }
}
