// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import kotlinx.collections.immutable.toImmutableList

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

private fun loaded(items: List<Favourite>, end: ListEnd = ListEnd.Nothing) = FavouritesContent.Loaded(
    items = items.toImmutableList(),
    end = end,
    titleLanguage = TitleLanguage.ROMAJI,
    nameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
)

private fun previewPerson(kind: PersonKind, id: Int, name: String) = Favourite.Person(
    // Never loaded: a preview has no network, and the screenshot test draws a picture of its own instead.
    PersonCard(
        kind,
        id,
        PersonName(first = name, full = name),
        PersonImage(medium = "https://example.com/portrait.png", large = null),
    ),
)

/** Invented titles, one of them too long for its two lines. */
internal val PreviewFavouriteAnime: List<MediaCard> = listOf(
    "Harbour Lights",
    "The Lantern Keeper’s Apprentice",
    "Clockwork Orchard",
    "I Was Reborn as the Weather Forecast and Now Everyone Plans Their Picnics Around Me",
    "Paper Boats",
    "Midnight Greenhouse",
    "Seven Umbrellas",
    "The Last Ferry North",
    "Tea at the Observatory",
    "Snowfall Radio",
    "Kites over Minato",
    "The Quiet Cartographer",
).mapIndexed { index, title ->
    MediaCard(
        id = index,
        type = MediaType.ANIME,
        format = null,
        status = null,
        isAdult = false,
        title = MediaTitle(romaji = title, english = null, native = null),
        cover = MediaCover(
            medium = "https://example.com/cover.png",
            large = null,
            extraLarge = null,
            color = "#1a78bb",
        ),
        episodes = null,
        chapters = null,
        volumes = null,
        startYear = null,
        // Which Favourites leaves out.
        weightedScore = 80,
        genres = emptyList(),
        nextAiringEpisode = null,
    )
}

private val PreviewCharacters = listOf(
    "Aoi Fujimori",
    "Ren Kisaragi",
    "Captain Bartholomew Wetherington-Smythe",
    "Yuzu",
    "Kohaku Amano",
    "Mio Shiranui",
    "Itsuki Hoshino",
)

private val PreviewStudios =
    listOf("Studio Paperlantern", "Kawauso Works", "Northlight Animation", "Tetrapod Pictures", "Seven Umbrellas")
