// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.api

import dev.vlamikx.anikanso.core.model.FavouriteKind
import kotlinx.coroutines.flow.Flow

/** The Viewer's Favourites, for the heart on the page of anything that can be one. */
interface Favourites {

    /** The heart of what has the [id] among its [kind], now and each time it changes. Null while there is no Viewer. */
    fun heart(kind: FavouriteKind, id: Int): Flow<Heart?>

    /**
     * Makes it a Favourite, the last one of its [kind], or no longer one. The [heart] flips at once, and back if this
     * fails. It works only online and is never tried again later (ADR-0066). A failure is an `AppError`, and
     * `AppError.TokenRefused` means that the Viewer has to log in again.
     *
     * A toggle that has begun is finished even when its caller is cancelled. One that a later toggle took back meanwhile
     * doesn't fail.
     */
    suspend fun toggle(kind: FavouriteKind, id: Int): Result<Unit>
}

/** Whether something is a Favourite, and whether that can be changed now, which it can't offline. */
data class Heart(val isFavourite: Boolean, val canToggle: Boolean)
