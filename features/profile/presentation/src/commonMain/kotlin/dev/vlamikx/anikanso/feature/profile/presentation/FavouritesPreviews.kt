// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.feature.profile.domain.Favourite

@FormFactorPreviews
@Composable
internal fun FavouritesScreenPreview() {
    FavouritesPreview(FavouritesState.Viewer(content = loaded(PreviewFavouriteAnime.map { Favourite.Media(it) })))
}

@FormFactorPreviews
@Composable
internal fun FavouritesCharactersPreview() {
    val people = PreviewCharacters.mapIndexed { index, name -> previewPerson(PersonKind.CHARACTER, index, name) }
    FavouritesPreview(FavouritesState.Viewer(tab = FavouriteKind.CHARACTER, content = loaded(people)))
}

@FormFactorPreviews
@Composable
internal fun FavouritesStudiosPreview() {
    val studios = PreviewStudios.mapIndexed { index, name -> previewPerson(PersonKind.STUDIO, index, name) }
    FavouritesPreview(FavouritesState.Viewer(tab = FavouriteKind.STUDIO, content = loaded(studios)))
}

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

@FormFactorPreviews
@Composable
internal fun FavouritesLoadingPreview() {
    FavouritesPreview(FavouritesState.Viewer(content = FavouritesContent.Loading))
}

@FormFactorPreviews
@Composable
internal fun FavouritesEmptyPreview() {
    FavouritesPreview(FavouritesState.Viewer(content = FavouritesContent.Empty))
}

@FormFactorPreviews
@Composable
internal fun FavouritesFailedPreview() {
    FavouritesPreview(FavouritesState.Viewer(content = FavouritesContent.Failed(LoadFailure.Offline)))
}

/** Logged out by AniList while only the first ones were there. */
@FormFactorPreviews
@Composable
internal fun FavouritesLapsedPreview() {
    val some = PreviewFavouriteAnime.take(4).map { Favourite.Media(it) }
    FavouritesPreview(FavouritesState.Viewer(lapsed = true, content = loaded(some)))
}

/** The first ones, when the rest couldn't be fetched. */
@FormFactorPreviews
@Composable
internal fun FavouritesLoadMoreFailedPreview() {
    val some = PreviewFavouriteAnime.take(3).map { Favourite.Media(it) }
    FavouritesPreview(FavouritesState.Viewer(content = loaded(some, ListEnd.LoadMoreFailed)))
}

@FormFactorPreviews
@Composable
internal fun FavouritesGuestPreview() {
    FavouritesPreview(FavouritesState.Guest)
}

@Composable
private fun FavouritesPreview(state: FavouritesState) {
    AniKansoPreview { FavouritesScreen(state = state, onEvent = {}) }
}
