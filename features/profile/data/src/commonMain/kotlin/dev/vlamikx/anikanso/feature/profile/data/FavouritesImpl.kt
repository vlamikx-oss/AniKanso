// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import androidx.room3.withWriteTransaction
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Connectivity
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.feature.profile.api.Favourites
import dev.vlamikx.anikanso.feature.profile.api.Heart
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

/**
 * The hearts over the stored Favourites. AniList can only turn a Favourite over, not set it, so this compares each answer
 * with what the Viewer wants, and turns it over once more when it is the opposite: the stored ones were old, or the Viewer
 * tapped again meanwhile.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class FavouritesImpl(
    private val remote: ProfileRemoteDataSource,
    private val fetch: FavouritesFetch,
    private val changes: FavouriteChanges,
    private val database: AppDatabase,
    private val connectivity: Connectivity,
    private val dispatchers: DispatcherProvider,
) : Favourites {

    private val tapped = changes.tapped

    override fun heart(kind: FavouriteKind, id: Int): Flow<Heart?> = combine(
        database.viewerDao().viewer(),
        database.favouriteDao().isFavourite(kind, id),
        connectivity.online,
    ) { viewer, isFavourite, online ->
        if (viewer == null) null else Heart(isFavourite, canToggle = online)
    }.distinctUntilChanged().flowOn(dispatchers.default)

    override suspend fun toggle(kind: FavouriteKind, id: Int): Result<Unit> = changes.finish {
        val target = FavouriteId(kind, id)
        // At once, whatever AniList is still asked.
        val viewerId = flip(target) ?: return@finish Result.failure(AppError.Unauthorized())
        try {
            changes.oneAtATime { settle(target, viewerId) }
        } finally {
            tapped.release(target)
        }
    }

    /** Stores the opposite of what is stored of [target], and gives whose it is. Null when there is no Viewer. */
    private suspend fun flip(target: FavouriteId): Int? = database.withWriteTransaction {
        val viewerId = database.viewerDao().id()
        if (viewerId != null) {
            storeWanted(target.kind, tapped.tap(target, stored = database.favouriteDao().ids(target.kind)))
        }
        viewerId
    }

    /** Makes AniList have what the Viewer wants of [target], also what they tapped since this began. */
    private suspend fun settle(target: FavouriteId, viewerId: Int): Result<Unit> {
        var taps = tapped[target]?.taps
        var requests = 0
        // The answer to an earlier tap may have settled this one, too.
        while (!tapped.isSettled(target)) {
            val tapsNow = tapped[target]?.taps
            if (tapsNow != taps) requests = 0
            taps = tapsNow
            if (requests++ == MOST_REQUESTS) return undo(target, viewerId, AppError.Unknown())

            val page = remote.toggleFavourite(target.kind, target.id, Lane.Now)
                .getOrElse { return undo(target, viewerId, it) }
            fetch.finish(viewerId, target.kind, page, Lane.Now).onFailure {
                // AniList did what it was asked. Only where that left the others isn't known, so they stay.
                log.w(it) { "Fetching the rest of the Favourites failed." }
                val isOnPage = page.items.any { favourite -> favourite.item.id == target.id }
                tapped.learn(target, isThere = isOnPage || !tapped.isOnAniList(target))
            }
        }
        return outcome(target)
    }

    /** Puts [target] back as AniList has it. That is no failure to someone who wants just that by now. */
    private suspend fun undo(target: FavouriteId, viewerId: Int, failure: Throwable): Result<Unit> =
        database.withWriteTransaction {
            // Nothing of a Viewer who has logged out is stored any more.
            if (database.viewerDao().id() != viewerId) return@withWriteTransaction Result.failure(failure)
            if (!tapped.isSettled(target)) tapped.giveUp(target, failure)?.let { storeWanted(target.kind, it) }
            outcome(target)
        }

    /** An earlier tap may have failed for this one, too. */
    private fun outcome(target: FavouriteId): Result<Unit> =
        tapped[target]?.failure?.let { Result.failure(it) } ?: Result.success(Unit)

    private suspend fun storeWanted(kind: FavouriteKind, ids: List<Int>) =
        database.favouriteWriteDao().replace(kind, ids, fetchedAt = null)
}

/** For what the Viewer wants: one, and another when the first turned it the wrong way. */
private const val MOST_REQUESTS = 2

private val log = Logger.withTag("Favourites")
