// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesPage
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** Gives the states that the test sends to each kind, and records what the ViewModel asked for. */
internal class FakeFavouritesRepository : FavouritesRepository {

    private val pages = FavouriteKind.entries.associateWith { MutableSharedFlow<Cached<FavouritesPage>>(replay = 1) }
    val stored = MutableStateFlow<FavouritesPage?>(null)
    val anime = MutableStateFlow(emptyList<MediaCard>())

    /** One for each time a kind was collected, and whether that was a refresh. */
    val loads = mutableListOf<Pair<FavouriteKind, Boolean>>()

    fun hasAnswer(kind: FavouriteKind): Boolean = pages.getValue(kind).replayCache.isNotEmpty()

    suspend fun emit(kind: FavouriteKind, page: Cached<FavouritesPage>) = pages.getValue(kind).emit(page)

    override fun favourites(kind: FavouriteKind, refresh: Boolean): Flow<Cached<FavouritesPage>> =
        pages.getValue(kind).onStart { loads += kind to refresh }

    override fun stored(kind: FavouriteKind): Flow<FavouritesPage?> = stored

    /** How often all of them were asked for again, and how that ends. */
    var refreshes = 0
        private set
    var refreshResult: Result<Unit> = Result.success(Unit)

    override suspend fun refreshAll(): Result<Unit> {
        refreshes++
        return refreshResult
    }

    /** One for each time all of a kind was asked for, which ends once the test completes [fetch]. */
    val fetches = mutableListOf<FavouriteKind>()
    var fetch = CompletableDeferred(Result.success(Unit))

    override suspend fun fetchAll(kind: FavouriteKind): Result<Unit> {
        fetches += kind
        return fetch.await()
    }

    /** Every order that was saved, and how that ends. */
    val orders = mutableListOf<Pair<FavouriteKind, List<Int>>>()
    var orderResult: Result<Unit> = Result.success(Unit)

    override suspend fun reorder(kind: FavouriteKind, ids: List<Int>): Result<Unit> {
        orders += kind to ids
        return orderResult
    }

    override fun firstAnime(count: Int): Flow<List<MediaCard>> = anime.map { it.take(count) }
}
