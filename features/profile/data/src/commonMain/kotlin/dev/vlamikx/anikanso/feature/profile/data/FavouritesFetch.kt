// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import dev.zacsweers.metro.Inject
import kotlin.time.Clock
import kotlin.time.Instant

/** Fetches all the Favourites of some kinds and makes the stored ones match them. */
@Inject
internal class FavouritesFetch(
    private val remote: ProfileRemoteDataSource,
    private val tapped: TappedHearts,
    private val database: AppDatabase,
    private val clock: Clock,
) {

    /**
     * Asks for the first pages of all the [kinds] in one request, and then for the later ones of each kind on their own.
     * A kind is stored once all of it is here. One that never was shows what there is of it sooner, page by page.
     *
     * What was stored by a fetch that began later stays: this one may have waited long for its later pages.
     *
     * It ends at the first failure, which is an `AppError`. The kinds that were stored before it stay so.
     */
    suspend fun run(viewerId: Int, kinds: Set<FavouriteKind>, lane: Lane): Result<Unit> {
        val started = Started(viewerId, clock.now())
        val first = remote.favourites(kinds, page = 1, lane).getOrElse { return Result.failure(it) }
        for ((kind, page) in first.pages) {
            store(started, first.viewerId, kind, page.items.inOrder(), isAll = !page.hasNextPage).onFailure {
                return Result.failure(it)
            }
        }
        for ((kind, page) in first.pages) {
            if (page.hasNextPage) {
                laterPages(kind, page, lane) { answer, items, isAll ->
                    store(started, answer.viewerId, kind, items.inOrder(), isAll)
                }.onFailure {
                    return Result.failure(it)
                }
            }
        }
        // A kind that AniList left out isn't one without Favourites.
        return if (first.pages.keys.containsAll(kinds)) Result.success(Unit) else Result.failure(AppError.NotFound())
    }

    /** For whom a run was started, and when. */
    private data class Started(val viewerId: Int, val at: Instant)

    /** All the Favourites of the [kind], in their order, whose [first] page is here already. It stores nothing. */
    suspend fun rest(
        viewerId: Int,
        kind: FavouriteKind,
        first: FetchedFavourites,
        lane: Lane,
    ): Result<List<Favourite>> {
        if (!first.hasNextPage) return Result.success(first.items.inOrder())
        return laterPages(kind, first, lane) { answer, _, _ ->
            if (answer.viewerId == viewerId) Result.success(Unit) else Result.failure(AppError.Unknown())
        }.map { it.inOrder() }
    }

    /** Stores [items] as all the Favourites of the [kind], in this order, as AniList had them [at] that time. */
    suspend fun store(viewerId: Int, at: Instant, kind: FavouriteKind, items: List<Favourite>): Result<Unit> =
        store(Started(viewerId, at), viewerId, kind, items, isAll = true)

    /** Asks for the pages after the [first] one, and gives [onPage] what there is after each. It gives the items of all. */
    private suspend fun laterPages(
        kind: FavouriteKind,
        first: FetchedFavourites,
        lane: Lane,
        onPage: suspend (answer: ViewerFavourites, items: List<FetchedFavourite>, isAll: Boolean) -> Result<Unit>,
    ): Result<List<FetchedFavourite>> {
        val items = first.items.toMutableList()
        var number = 2
        do {
            val answer = remote.favourites(setOf(kind), number++, lane).getOrElse { return Result.failure(it) }
            val page = answer.pages[kind] ?: return Result.failure(AppError.NotFound())
            items += page.items
            onPage(answer, items, !page.hasNextPage).onFailure { return Result.failure(it) }
        } while (page.hasNextPage)
        return Result.success(items)
    }

    /**
     * Stores the [items] of the [kind], which are of the Viewer [ownerId], but keeps the hearts that were tapped and that
     * AniList hasn't answered yet as the Viewer wants them. It stores nothing once the Viewer's data was wiped, or is
     * someone else's: they logged out while AniList was answering.
     */
    private suspend fun store(
        started: Started,
        ownerId: Int,
        kind: FavouriteKind,
        items: List<Favourite>,
        isAll: Boolean,
    ): Result<Unit> {
        val isTheirs = ownerId == started.viewerId && database.withWriteTransaction {
            val isTheirs = database.viewerDao().id() == started.viewerId
            val ids = tapped.applyTo(kind, items.map { it.id })
            if (isTheirs && isWanted(kind, ids.size, started.at, isAll)) {
                database.catalogueDao().upsert(
                    media = items.mapNotNull { (it as? Favourite.Media)?.card },
                    people = items.mapNotNull { (it as? Favourite.Person)?.card },
                )
                database.favouriteWriteDao().replace(kind, ids, started.at.takeIf { isAll })
            }
            isTheirs
        }
        return if (isTheirs) Result.success(Unit) else Result.failure(AppError.Unknown())
    }

    /**
     * Whether [count] of a [kind] are to take the place of what is stored: all of them unless a later fetch stored its
     * own, and the first ones only while there never were all, and when they are more. An old list stays until all of a
     * new one is here.
     */
    private suspend fun isWanted(kind: FavouriteKind, count: Int, startedAt: Instant, isAll: Boolean): Boolean {
        val favourites = database.favouriteDao()
        val stored = favourites.syncs().find { it.kind == kind }?.fetchedAt
        if (!isAll) return stored == null && count > favourites.count(kind)
        // One from the future was stored while the device's clock was ahead, and not later.
        val isLater = stored != null && stored > startedAt && stored <= clock.now()
        return !isLater
    }
}

/**
 * Each Favourite once, by AniList's number for its place. Those that share a number stay as AniList gave them, and one
 * without a number goes last. The list may have changed between two pages, so that one is on both.
 */
private fun List<FetchedFavourite>.inOrder(): List<Favourite> =
    sortedBy { it.order ?: Int.MAX_VALUE }.map { it.item }.distinctBy { it.id }
