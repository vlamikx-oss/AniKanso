// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.core.network.toPersonCard
import dev.vlamikx.anikanso.feature.profile.data.graphql.ViewerFavouritesQuery
import dev.vlamikx.anikanso.feature.profile.data.graphql.fragment.FavouriteMediaFields
import dev.vlamikx.anikanso.feature.profile.domain.Favourite

/** One page of the Favourites of the Viewer [viewerId], for each kind that was asked for and that AniList gave. */
internal data class ViewerFavourites(val viewerId: Int, val pages: Map<FavouriteKind, FetchedFavourites>)

internal data class FetchedFavourites(val items: List<FetchedFavourite>, val hasNextPage: Boolean)

/** A Favourite and AniList's number for its place. Several can have the same one, and there are gaps. */
internal data class FetchedFavourite(val item: Favourite, val order: Int?)

/** The pages, or null when AniList leaves out the Favourites as a whole. */
internal fun ViewerFavouritesQuery.Viewer.toViewerFavourites(): ViewerFavourites? = favourites?.run {
    val pages = mapOf(
        FavouriteKind.ANIME to anime?.favouriteMediaFields?.toPage(),
        FavouriteKind.MANGA to manga?.favouriteMediaFields?.toPage(),
        FavouriteKind.CHARACTER to characters?.run {
            page(edges, pageInfo?.hasNextPage) {
                person(it.node?.characterCardFields?.toPersonCard(), it.favouriteOrder)
            }
        },
        FavouriteKind.STAFF to staff?.run {
            page(edges, pageInfo?.hasNextPage) { person(it.node?.staffCardFields?.toPersonCard(), it.favouriteOrder) }
        },
        FavouriteKind.STUDIO to studios?.run {
            page(edges, pageInfo?.hasNextPage) { person(it.node?.studioCardFields?.toPersonCard(), it.favouriteOrder) }
        },
    )
    ViewerFavourites(id, pages.mapNotNull { (kind, page) -> page?.let { kind to it } }.toMap())
}

private fun FavouriteMediaFields.toPage() = page(edges, pageInfo?.hasNextPage) { edge ->
    edge.node?.mediaCardFields?.toMediaCard()?.let { FetchedFavourite(Favourite.Media(it), edge.favouriteOrder) }
}

/**
 * Without what AniList leaves out, and media of a type the app doesn't know. An answer that doesn't say what is on the
 * page, or whether there is another, is none: what it lacks would be taken for all there is.
 */
private fun <Edge : Any> page(
    edges: List<Edge?>?,
    hasNextPage: Boolean?,
    transform: (Edge) -> FetchedFavourite?,
): FetchedFavourites? {
    if (edges == null || hasNextPage == null) return null
    return FetchedFavourites(
        items = edges.filterNotNull().mapNotNull(transform),
        // A page with nothing on it is the last one, whatever AniList says.
        hasNextPage = hasNextPage && edges.isNotEmpty(),
    )
}

private fun person(card: PersonCard?, order: Int?) = card?.let { FetchedFavourite(Favourite.Person(it), order) }
