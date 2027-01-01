// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.mapValue
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.MediaEntity
import dev.vlamikx.anikanso.core.database.cached
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesPage
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Instant

/** The Favourites from their table, which this fills through [fetch] when what someone looks at is old. */
@OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
@ContributesBinding(AppScope::class)
@Inject
internal class FavouritesRepositoryImpl(
    private val fetch: FavouritesFetch,
    private val changes: FavouriteChanges,
    private val order: FavouritesOrder,
    private val database: AppDatabase,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) : FavouritesRepository {

    /** They belong to one Viewer, so another one, or none after a logout, starts over and stops the request. */
    override fun favourites(kind: FavouriteKind, refresh: Boolean): Flow<Cached<FavouritesPage>> =
        database.viewerDao().viewer().map { it?.id }.distinctUntilChanged().flatMapLatest { viewerId ->
            if (viewerId == null) flowOf(Cached.Loading) else cachedPage(viewerId, kind, refresh)
        }.distinctUntilChanged()

    override fun stored(kind: FavouriteKind): Flow<FavouritesPage?> = storedPage(kind).map { it?.page }

    override suspend fun refreshAll(): Result<Unit> {
        val viewerId = database.viewerDao().id() ?: return Result.success(Unit)
        return fetch.run(viewerId, FavouriteKind.entries.toSet(), Lane.Later)
    }

    override suspend fun fetchAll(kind: FavouriteKind): Result<Unit> {
        val viewerId = database.viewerDao().id() ?: return Result.failure(AppError.Unauthorized())
        // After a change that AniList hasn't answered yet, which this has to include.
        return changes.oneAtATime { fetch.run(viewerId, setOf(kind), Lane.Now) }
    }

    override suspend fun reorder(kind: FavouriteKind, ids: List<Int>): Result<Unit> = order.save(kind, ids)

    override fun firstAnime(count: Int): Flow<List<MediaCard>> = database.viewerDao().optionValues()
        .flatMapLatest { database.favouriteDao().media(MediaType.ANIME, it.displayAdultContent, limit = count) }
        .map { media -> media.map(MediaEntity::toCard) }
        .distinctUntilChanged()
        .flowOn(dispatchers.default)

    private fun cachedPage(viewerId: Int, kind: FavouriteKind, refresh: Boolean): Flow<Cached<FavouritesPage>> {
        val failure = MutableStateFlow<Throwable?>(null)
        return cached(
            row = storedPage(kind),
            // The first ones alone are always due.
            fetchedAt = { it.fetchedAt ?: Instant.DISTANT_PAST },
            ttl = CacheTtl.Favourites,
            clock = clock,
            force = refresh,
            fetch = { fetch.run(viewerId, setOf(kind), Lane.Now).also { failure.value = it.exceptionOrNull() } },
        ).map { row ->
            val page = row.mapValue { it.page }
            // `cached` lets go of a failure when the row changes. The first ones can arrive with it or after it, and
            // nothing would say then that the rest is not on its way.
            val lacksReason = page is Cached.Content && !page.refreshing && !page.value.isComplete
            if (lacksReason) page.copy(failure = page.failure ?: failure.value) else page
        }
    }

    /**
     * What is stored of the [kind], or null when nothing is. The items are read after when they were fetched, and both
     * are written at once, so no list ever shows as complete before it is.
     */
    private fun storedPage(kind: FavouriteKind): Flow<StoredFavourites?> =
        database.viewerDao().optionValues().flatMapLatest { options ->
            database.favouriteDao().fetchedAt(kind).distinctUntilChanged().flatMapLatest { fetchedAt ->
                items(kind, options.displayAdultContent).map { items ->
                    if (fetchedAt == null && items.isEmpty()) return@map null
                    val page = FavouritesPage(
                        items = items,
                        isComplete = fetchedAt != null,
                        titleLanguage = options.titleLanguage,
                        nameLanguage = options.staffNameLanguage,
                    )
                    StoredFavourites(page, fetchedAt)
                }
            }
        }.distinctUntilChanged().flowOn(dispatchers.default)

    private fun items(kind: FavouriteKind, showAdult: Boolean): Flow<List<Favourite>> = when (kind) {
        FavouriteKind.ANIME -> media(MediaType.ANIME, showAdult)
        FavouriteKind.MANGA -> media(MediaType.MANGA, showAdult)
        FavouriteKind.CHARACTER -> people(PersonKind.CHARACTER)
        FavouriteKind.STAFF -> people(PersonKind.STAFF)
        FavouriteKind.STUDIO -> people(PersonKind.STUDIO)
    }

    private fun media(type: MediaType, showAdult: Boolean) = database.favouriteDao().media(type, showAdult)
        .map { media -> media.map { Favourite.Media(it.toCard()) } }

    private fun people(kind: PersonKind) = database.favouriteDao().people(kind)
        .map { people -> people.map { Favourite.Person(it.toCard()) } }

    /** All of them were fetched at [fetchedAt], or only the first ones when that is null. */
    private data class StoredFavourites(val page: FavouritesPage, val fetchedAt: Instant?)
}
