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

/** Fetches all the Favourites of some kinds and makes the stored ones match them. */
@Inject
internal class FavouritesFetch(
    private val remote: ProfileRemoteDataSource,
    private val database: AppDatabase,
    private val clock: Clock,
) {

    /**
     * Asks for the first pages of all the [kinds] in one request, and then for the later ones of each kind on their own.
     * A kind is stored once all of it is here. One that never was shows what there is of it sooner, page by page.
     *
     * It ends at the first failure, which is an `AppError`. The kinds that were stored before it stay so.
     */
    suspend fun run(viewerId: Int, kinds: Set<FavouriteKind>, lane: Lane): Result<Unit> {
        val first = remote.favourites(kinds, page = 1, lane).getOrElse { return Result.failure(it) }
        for ((kind, page) in first.pages) {
            store(viewerId, first, kind, page.items, isAll = !page.hasNextPage).onFailure { return Result.failure(it) }
        }
        for ((kind, page) in first.pages) {
            if (page.hasNextPage) fetchRest(viewerId, kind, page.items, lane).onFailure { return Result.failure(it) }
        }
        // A kind that AniList left out isn't one without Favourites.
        return if (first.pages.keys.containsAll(kinds)) Result.success(Unit) else Result.failure(AppError.NotFound())
    }

    private suspend fun fetchRest(
        viewerId: Int,
        kind: FavouriteKind,
        firstItems: List<FetchedFavourite>,
        lane: Lane,
    ): Result<Unit> {
        val items = firstItems.toMutableList()
        var number = 2
        do {
            val answer = remote.favourites(setOf(kind), number++, lane).getOrElse { return Result.failure(it) }
            val page = answer.pages[kind] ?: return Result.failure(AppError.NotFound())
            items += page.items
            store(viewerId, answer, kind, items, isAll = !page.hasNextPage).onFailure { return Result.failure(it) }
        } while (page.hasNextPage)
        return Result.success(Unit)
    }

    /**
     * Stores the [fetched] ones of the [kind], which are of the Viewer that [answer] says. It stores nothing once the
     * Viewer's data was wiped, or is someone else's: they logged out while AniList was answering.
     */
    private suspend fun store(
        viewerId: Int,
        answer: ViewerFavourites,
        kind: FavouriteKind,
        fetched: List<FetchedFavourite>,
        isAll: Boolean,
    ): Result<Unit> {
        val items = fetched.inOrder()
        val isTheirs = answer.viewerId == viewerId && database.withWriteTransaction {
            val isTheirs = database.viewerDao().id() == viewerId
            if (isTheirs && (isAll || showsMore(kind, items.size))) {
                database.catalogueDao().upsert(
                    media = items.mapNotNull { (it as? Favourite.Media)?.card },
                    people = items.mapNotNull { (it as? Favourite.Person)?.card },
                )
                database.favouriteWriteDao().replace(kind, items.map { it.id }, clock.now().takeIf { isAll })
            }
            isTheirs
        }
        return if (isTheirs) Result.success(Unit) else Result.failure(AppError.Unknown())
    }

    /** Whether the first [count] of a [kind] are more than what is stored. An old list stays until all of a new one is here. */
    private suspend fun showsMore(kind: FavouriteKind, count: Int): Boolean = with(database.favouriteDao()) {
        syncs().none { it.kind == kind } && count > count(kind)
    }
}

/**
 * Each Favourite once, by AniList's number for its place. Those that share a number stay as AniList gave them, and one
 * without a number goes last. The list may have changed between two pages, so that one is on both.
 */
private fun List<FetchedFavourite>.inOrder(): List<Favourite> =
    sortedBy { it.order ?: Int.MAX_VALUE }.map { it.item }.distinctBy { it.id }

private val Favourite.id: Int
    get() = when (this) {
        is Favourite.Media -> card.id
        is Favourite.Person -> card.id
    }
