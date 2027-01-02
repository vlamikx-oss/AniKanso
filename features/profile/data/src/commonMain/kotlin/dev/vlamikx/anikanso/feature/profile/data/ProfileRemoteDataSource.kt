// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.feature.profile.domain.Stats

/**
 * What the profile Feature asks AniList for. [ApolloProfileRemoteDataSource] asks it,
 * [SampleProfileRemoteDataSource] answers in the Offline sample, and [BoundProfileRemoteDataSource] picks one
 * of them.
 *
 * Every method takes the lane of its request, because only the caller knows whether someone waits for the answer.
 */
internal interface ProfileRemoteDataSource {

    /** The Stats of the Viewer the token belongs to. A failure is an `AppError`. */
    suspend fun stats(lane: Lane = Lane.Now): Result<ViewerStats>

    /**
     * The [page] of the Favourites of each of these [kinds], in one request, 25 of a kind at most. The Viewer is the one
     * the token belongs to. A failure is an `AppError`.
     */
    suspend fun favourites(kinds: Set<FavouriteKind>, page: Int, lane: Lane = Lane.Now): Result<ViewerFavourites>

    /**
     * Makes the [id] one of the Viewer's Favourites of the [kind], or no longer one, whichever it isn't now. Gives the first
     * page of that kind as it is afterwards. A failure is an `AppError`.
     */
    suspend fun toggleFavourite(kind: FavouriteKind, id: Int, lane: Lane = Lane.Now): Result<FetchedFavourites>

    /**
     * Puts the Viewer's Favourites of the [kind] in the order of these [ids], which are all of them. A failure is an
     * `AppError`.
     */
    suspend fun reorderFavourites(kind: FavouriteKind, ids: List<Int>, lane: Lane = Lane.Now): Result<Unit>
}

/** The [stats] of the Viewer [viewerId]. */
internal data class ViewerStats(val viewerId: Int, val stats: Stats)
