// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.PartialDate
import dev.vlamikx.anikanso.core.model.Season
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
    /** Whether AniList lets nobody make it a Favourite. */
    val isFavouriteBlocked: Boolean = false,
    /** The synopsis, in AniList's HTML. */
    val description: String? = null,
    val trailer: Trailer? = null,
    val startDate: PartialDate? = null,
    val endDate: PartialDate? = null,
    /** The Season it starts in. Only that of an anime is one to browse. */
    val season: Season? = null,
    /** The studios that made it, and its producers. */
    val studios: List<MediaStudio> = emptyList(),
    val producers: List<MediaStudio> = emptyList(),
    val source: MediaSource? = null,
    /** The other names AniList knows it by. */
    val synonyms: List<String> = emptyList(),
    /** The best fitting one first. Adult ones only while adult content is on. */
    val tags: List<MediaTag> = emptyList(),
    /** Where to watch or read it, and then the other pages about it. */
    val links: List<MediaLink> = emptyList(),
)

/** A studio, or another company behind a title. */
data class MediaStudio(val id: Int, val name: String)

/** The video at [url] on [site], such as "YouTube", and a still of it. */
data class Trailer(val url: String, val site: String, val thumbnail: String?)

/** A tag, and how well it fits: its [rank] is out of 100. A spoiler gives away something about a title. */
data class MediaTag(val name: String, val rank: Int?, val description: String?, val isSpoiler: Boolean)

/**
 * A page on another [site], and the [language] it is in where AniList names one, such as "Japanese". One can watch or read
 * the title on a [streaming][isStreaming] site.
 */
data class MediaLink(val url: String, val site: String, val language: String?, val isStreaming: Boolean)
