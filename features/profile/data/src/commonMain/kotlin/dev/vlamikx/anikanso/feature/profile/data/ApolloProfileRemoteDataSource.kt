// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import com.apollographql.apollo.ApolloClient
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.network.asViewer
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.inLane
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
                data.Viewer?.toViewerFavourites()?.let { Result.success(it) } ?: Result.failure(AppError.NotFound())
            },
            onFailure = { Result.failure(it) },
        )
    }
}
