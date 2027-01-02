// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.feature.profile.domain.Favourite

@FormFactorPreviews
@Composable
internal fun FavouritesEditOrderPreview() {
    val titles = PreviewFavouriteAnime.map { Favourite.Media(it) }
    FavouritesPreview(FavouritesState.Viewer(content = loaded(titles), order = editing(titles)))
}

/** Offline by now, so that it can't be saved. */
@FormFactorPreviews
@Composable
internal fun FavouritesEditOrderOfflinePreview() {
    val studios = PreviewStudios.mapIndexed { index, name -> previewPerson(PersonKind.STUDIO, index, name) }
    FavouritesPreview(
        FavouritesState.Viewer(
            tab = FavouriteKind.STUDIO,
            content = loaded(studios),
            isOnline = false,
            order = editing(studios),
        ),
    )
}

/** All of them are being fetched first. */
@FormFactorPreviews
@Composable
internal fun FavouritesEditOrderLoadingPreview() {
    val titles = PreviewFavouriteAnime.map { Favourite.Media(it) }
    FavouritesPreview(FavouritesState.Viewer(content = loaded(titles), order = EditOrder.Loading))
}
