// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.MediaCard
import kotlinx.coroutines.flow.Flow

/** The Viewer's Favourites, kept on the device. A Sync brings them, and so does looking at old ones. */
interface FavouritesRepository {

    /**
     * The Favourites of the [kind]. What is stored shows at once, and a collection fetches them when they were never all
     * fetched, when they are old, or with [refresh], for someone who asked for it. Collect again to check again. A
     * failure is an `AppError`.
     *
     * It is loading until there is a Viewer. This needs their token: while the Session is lapsed, use [stored].
     */
    fun favourites(kind: FavouriteKind, refresh: Boolean = false): Flow<Cached<FavouritesPage>>

    /** The Favourites of the [kind] as they were last fetched, or null when they never were. It fetches nothing. */
    fun stored(kind: FavouriteKind): Flow<FavouritesPage?>

    /**
     * Fetches the Favourites of every kind again, once nothing more urgent is asked of AniList. A failure is an `AppError`.
     */
    suspend fun refreshAll(): Result<Unit>

    /** The first [count] favourite anime on the device. It fetches nothing. */
    fun firstAnime(count: Int): Flow<List<MediaCard>>
}
