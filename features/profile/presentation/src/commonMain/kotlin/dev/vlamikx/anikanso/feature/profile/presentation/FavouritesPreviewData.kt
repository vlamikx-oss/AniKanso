// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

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
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import kotlinx.collections.immutable.toImmutableList

// What the previews of the Favourites show.

internal fun loaded(items: List<Favourite>, end: ListEnd = ListEnd.Nothing) = FavouritesContent.Loaded(
    items = items.toImmutableList(),
    end = end,
    titleLanguage = TitleLanguage.ROMAJI,
    nameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
)

internal fun editing(items: List<Favourite>) = EditOrder.Editing(
    items = items.toImmutableList(),
    titleLanguage = TitleLanguage.ROMAJI,
    nameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
)

internal fun previewPerson(kind: PersonKind, id: Int, name: String) = Favourite.Person(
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

internal val PreviewCharacters = listOf(
    "Aoi Fujimori",
    "Ren Kisaragi",
    "Captain Bartholomew Wetherington-Smythe",
    "Yuzu",
    "Kohaku Amano",
    "Mio Shiranui",
    "Itsuki Hoshino",
)

internal val PreviewStudios =
    listOf("Studio Paperlantern", "Kawauso Works", "Northlight Animation", "Tetrapod Pictures", "Seven Umbrellas")
