// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.HeartTaps
import dev.vlamikx.anikanso.feature.profile.api.Favourites
import dev.vlamikx.anikanso.feature.profile.api.Heart
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow

/** What the Viewer has of a title, for its page: its entry in their [library], and its heart. */
@Inject
internal class ViewerMedia(
    val library: MediaLibrary,
    private val favourites: Favourites,
    private val taps: HeartTaps,
) {
    /** The heart of the media [mediaId], which is of this [type]. Null for a Guest. */
    fun heart(type: MediaType, mediaId: Int): Flow<Heart?> = favourites.heart(type.favouriteKind, mediaId)

    /** Turns that heart over. [onLapsed] is called when the Viewer has to log in again for it. */
    fun tapHeart(type: MediaType, mediaId: Int, onLapsed: () -> Unit) {
        val kind = type.favouriteKind
        taps.tap(target = kind to mediaId, toggle = { favourites.toggle(kind, mediaId) }, onLapsed = onLapsed)
    }
}

private val MediaType.favouriteKind: FavouriteKind
    get() = when (this) {
        MediaType.ANIME -> FavouriteKind.ANIME
        MediaType.MANGA -> FavouriteKind.MANGA
    }
