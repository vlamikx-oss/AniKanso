// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.network.asViewer
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.feature.profile.data.graphql.ToggleFavouriteMutation
import dev.vlamikx.anikanso.feature.profile.data.graphql.UpdateFavouriteOrderMutation
import dev.vlamikx.anikanso.feature.profile.data.graphql.ViewerFavouritesQuery
import dev.vlamikx.anikanso.feature.profile.data.graphql.ViewerStatsQuery
import dev.zacsweers.metro.Inject

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloProfileRemoteDataSource(private val client: ApolloClient) : ProfileRemoteDataSource {

    override suspend fun stats(lane: Lane): Result<ViewerStats> =
        client.query(ViewerStatsQuery()).inLane(lane).asViewer().executeForData().fold(
            onSuccess = { data ->
                // An answer without the totals of both types says nothing about the Library, so it isn't an empty one.
                data.Viewer?.toViewerStats()?.let { Result.success(it) } ?: Result.failure(AppError.NotFound())
            },
            onFailure = { Result.failure(it) },
        )

    override suspend fun favourites(kinds: Set<FavouriteKind>, page: Int, lane: Lane): Result<ViewerFavourites> {
        val query = ViewerFavouritesQuery(
            page = page,
            anime = FavouriteKind.ANIME in kinds,
            manga = FavouriteKind.MANGA in kinds,
            characters = FavouriteKind.CHARACTER in kinds,
            staff = FavouriteKind.STAFF in kinds,
            studios = FavouriteKind.STUDIO in kinds,
        )
        return client.query(query).inLane(lane).asViewer().executeForData().fold(
            onSuccess = { data ->
                val viewer = data.Viewer
                val pages = viewer?.favourites?.favouritePages?.toPages()
                if (pages == null) {
                    Result.failure(AppError.NotFound())
                } else {
                    Result.success(ViewerFavourites(viewer.id, pages))
                }
            },
            onFailure = { Result.failure(it) },
        )
    }

    override suspend fun toggleFavourite(kind: FavouriteKind, id: Int, lane: Lane): Result<FetchedFavourites> {
        fun idOf(asked: FavouriteKind) = if (kind == asked) Optional.present(id) else Optional.absent()
        val mutation = ToggleFavouriteMutation(
            animeId = idOf(FavouriteKind.ANIME),
            mangaId = idOf(FavouriteKind.MANGA),
            characterId = idOf(FavouriteKind.CHARACTER),
            staffId = idOf(FavouriteKind.STAFF),
            studioId = idOf(FavouriteKind.STUDIO),
            page = 1,
            anime = kind == FavouriteKind.ANIME,
            manga = kind == FavouriteKind.MANGA,
            characters = kind == FavouriteKind.CHARACTER,
            staff = kind == FavouriteKind.STAFF,
            studios = kind == FavouriteKind.STUDIO,
        )
        return client.mutation(mutation).inLane(lane).asViewer().executeForData().fold(
            onSuccess = { data ->
                data.ToggleFavourite?.favouritePages?.toPages()?.get(kind)?.let { Result.success(it) }
                    ?: Result.failure(AppError.NotFound())
            },
            onFailure = { Result.failure(it) },
        )
    }

    override suspend fun reorderFavourites(kind: FavouriteKind, ids: List<Int>, lane: Lane): Result<Unit> {
        fun idsOf(asked: FavouriteKind) = if (kind == asked) Optional.present(ids) else Optional.absent()
        fun placesOf(asked: FavouriteKind) =
            if (kind == asked) Optional.present(ids.indices.toList()) else Optional.absent()
        val mutation = UpdateFavouriteOrderMutation(
            animeIds = idsOf(FavouriteKind.ANIME),
            animeOrder = placesOf(FavouriteKind.ANIME),
            mangaIds = idsOf(FavouriteKind.MANGA),
            mangaOrder = placesOf(FavouriteKind.MANGA),
            characterIds = idsOf(FavouriteKind.CHARACTER),
            characterOrder = placesOf(FavouriteKind.CHARACTER),
            staffIds = idsOf(FavouriteKind.STAFF),
            staffOrder = placesOf(FavouriteKind.STAFF),
            studioIds = idsOf(FavouriteKind.STUDIO),
            studioOrder = placesOf(FavouriteKind.STUDIO),
        )
        return client.mutation(mutation).inLane(lane).asViewer().executeForData().fold(
            onSuccess = { data ->
                if (data.UpdateFavouriteOrder == null) Result.failure(AppError.NotFound()) else Result.success(Unit)
            },
            onFailure = { Result.failure(it) },
        )
    }
}
