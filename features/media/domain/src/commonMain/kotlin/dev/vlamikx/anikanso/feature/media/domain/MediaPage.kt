// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.TitleLanguage

/** What the device has for the page of an anime or manga. */
sealed interface MediaPage {

    /** It is adult, and adult content is off. AniList isn't asked for more. */
    data object Hidden : MediaPage

    /** The [media], named in [titleLanguage], and what AniList adds to its card, or null until that was fetched once. */
    data class Shown(val media: MediaCard, val titleLanguage: TitleLanguage, val top: MediaTop?) : MediaPage
}

/** What the top of the page shows that no card has. Null is unknown. */
data class MediaTop(
    val bannerImage: String?,
    /** The minutes an episode takes. */
    val duration: Int?,
    /** The plain average of AniList's users, from 1 to 100. The card has the weighted one. */
    val meanScore: Int?,
    /** In how many Libraries it is. */
    val popularity: Int?,
    /** How many people have it among their Favourites. */
    val favourites: Int?,
)
