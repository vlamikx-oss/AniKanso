// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import androidx.room3.withWriteTransaction
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Connectivity
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.core.common.cancelChildrenAndJoin
import dev.vlamikx.anikanso.core.common.mapFailure
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.feature.profile.api.Favourites
import dev.vlamikx.anikanso.feature.profile.api.Heart
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/**
 * The hearts over the stored Favourites. AniList can only turn a Favourite over, not set it, so this compares each answer
 * with what the Viewer wants, and turns it over once more when it is the opposite: the stored ones were old, or the Viewer
 * tapped again meanwhile.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<Favourites>())
@ContributesIntoSet(AppScope::class, binding = binding<ViewerWork>())
@Inject
internal class FavouritesImpl(
    private val remote: ProfileRemoteDataSource,
    private val fetch: FavouritesFetch,
    private val tapped: TappedHearts,
    private val database: AppDatabase,
    private val connectivity: Connectivity,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) : Favourites,
    ViewerWork {

    /** A toggle runs here, not in whoever asked for it: their page may close before AniList answers. */
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /** One request at a time, so that each answer is compared with what the one before it left. */
    private val requests = Mutex()

    override fun heart(kind: FavouriteKind, id: Int): Flow<Heart?> = combine(
        database.viewerDao().viewer(),
        database.favouriteDao().isFavourite(kind, id),
        connectivity.online,
    ) { viewer, isFavourite, online ->
        if (viewer == null) null else Heart(isFavourite, canToggle = online)
    }.distinctUntilChanged().flowOn(dispatchers.default)

    override suspend fun toggle(kind: FavouriteKind, id: Int): Result<Unit> = scope.async {
        val target = FavouriteId(kind, id)
        runSuspendCatching {
            // At once, whatever AniList is still asked.
            val viewerId = flip(target) ?: return@runSuspendCatching Result.failure(AppError.Unauthorized())
            try {
                requests.withLock { settle(target, viewerId) }
            } finally {
                tapped.release(target)
            }
        }.mapFailure { AppError.Unknown(it) }.getOrElse { Result.failure(it) }
    }.await()

    override suspend fun cancelRunning() {
        scope.cancelChildrenAndJoin()
        tapped.clear()
    }

    /** Stores the opposite of what is stored of [target], and gives whose it is. Null when there is no Viewer. */
    private suspend fun flip(target: FavouriteId): Int? = database.withWriteTransaction {
        val viewerId = database.viewerDao().id()
        if (viewerId != null) {
            val ids = database.favouriteDao().ids(target.kind)
            tapped.tap(target, ids.indexOf(target.id).takeIf { it >= 0 })
            storeWanted(target.kind, ids)
        }
        viewerId
    }

    /** Makes AniList have what the Viewer wants of [target]. */
    private suspend fun settle(target: FavouriteId, viewerId: Int): Result<Unit> {
        repeat(MOST_REQUESTS) {
            // The answer to an earlier tap may have settled this one, too.
            if (isSettled(target)) return Result.success(Unit)
            val wasThere = tapped[target]?.isOnAniList == true
            val page = remote.toggleFavourite(target.kind, target.id, Lane.Now).getOrElse { return undo(target, it) }
            val answeredAt = clock.now()
            fetch.rest(viewerId, target.kind, page, Lane.Now)
                .onSuccess { items ->
                    tapped.learn(target, items.map { it.id }.indexOf(target.id).takeIf { it >= 0 })
                    fetch.store(viewerId, answeredAt, target.kind, items)
                }
                .onFailure { failure ->
                    // AniList did what it was asked. Only where that left the others isn't known, so they stay.
                    log.w(failure) { "Fetching the rest of the Favourites failed." }
                    tapped.learn(target, page.items.size.takeUnless { wasThere })
                }
        }
        return if (isSettled(target)) Result.success(Unit) else undo(target, AppError.Unknown())
    }

    private fun isSettled(target: FavouriteId): Boolean = tapped[target]?.run { isWanted == isOnAniList } ?: true

    /** Puts [target] back as AniList has it. That is no failure to someone who wants just that by now. */
    private suspend fun undo(target: FavouriteId, failure: Throwable): Result<Unit> = database.withWriteTransaction {
        if (isSettled(target)) return@withWriteTransaction Result.success(Unit)
        tapped.giveUp(target)
        storeWanted(target.kind, database.favouriteDao().ids(target.kind))
        Result.failure(failure)
    }

    private suspend fun storeWanted(kind: FavouriteKind, ids: List<Int>) =
        database.favouriteWriteDao().replace(kind, tapped.applyTo(kind, ids), fetchedAt = null)
}

/** One, and another when the first turned it the wrong way. */
private const val MOST_REQUESTS = 2

private val log = Logger.withTag("Favourites")
