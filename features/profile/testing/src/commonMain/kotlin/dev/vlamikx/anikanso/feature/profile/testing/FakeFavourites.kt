// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.testing

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.feature.profile.api.Favourites
import dev.vlamikx.anikanso.feature.profile.api.Heart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/**
 * Favourites in memory. A toggle flips the heart and records what was [toggled]. One made while [failure] is set, such as
 * [Refused] or [Lapsed], changes nothing and fails with it.
 */
class FakeFavourites(var failure: AppError? = null) : Favourites {

    /** What is a Favourite now. */
    val all = MutableStateFlow(emptySet<Pair<FavouriteKind, Int>>())

    /** What every heart needs to be there, and to be enabled. */
    val hasViewer = MutableStateFlow(true)
    val online = MutableStateFlow(true)

    private val recorded = mutableListOf<Pair<FavouriteKind, Int>>()

    /** Every toggle so far, the oldest first, whether or not it failed. */
    val toggled: List<Pair<FavouriteKind, Int>> get() = recorded.toList()

    override fun heart(kind: FavouriteKind, id: Int): Flow<Heart?> =
        combine(all, hasViewer, online) { all, hasViewer, online ->
            if (hasViewer) Heart(isFavourite = kind to id in all, canToggle = online) else null
        }

    override suspend fun toggle(kind: FavouriteKind, id: Int): Result<Unit> {
        val target = kind to id
        recorded += target
        failure?.let { return Result.failure(it) }
        all.update { if (target in it) it - target else it + target }
        return Result.success(Unit)
    }

    companion object {
        /** AniList is down. */
        val Refused = AppError.NotAnswering()

        /** AniList no longer accepts the Viewer's token. */
        val Lapsed = AppError.TokenRefused()
    }
}
