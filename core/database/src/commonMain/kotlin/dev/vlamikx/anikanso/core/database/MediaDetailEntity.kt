// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey
import androidx.room3.Relation
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaSource
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * What only Media details shows of an anime or manga, all of it from the one request for the top of that page. It is
 * written together with the media's card and deleted with it. Null is what AniList doesn't know.
 */
@Entity(
    tableName = "media_detail",
    foreignKeys = [ForeignKey(MediaEntity::class, ["id"], ["mediaId"], onDelete = ForeignKey.CASCADE)],
)
data class MediaDetailEntity(
    @PrimaryKey val mediaId: Int,
    /** The other names AniList knows it by. */
    val synonyms: List<String>,
    val bannerImage: String?,
    /** The synopsis, in AniList's HTML. */
    val description: String?,
    /** The day it starts. Any part of it may be unknown, and so may any of the day it ends. */
    val startYear: Int?,
    val startMonth: Int?,
    val startDay: Int?,
    val endYear: Int?,
    val endMonth: Int?,
    val endDay: Int?,
    val season: MediaSeason?,
    val seasonYear: Int?,
    /** The minutes an episode takes. */
    val duration: Int?,
    val source: MediaSource?,
    /** The plain average of AniList's users, from 1 to 100. */
    val meanScore: Int?,
    /** In how many Libraries it is. */
    val popularity: Int?,
    /** How many people have it among their Favourites. */
    val favourites: Int?,
    /** Whether AniList lets nobody add it to their Favourites. */
    val isFavouriteBlocked: Boolean,
    /** The trailer's id on [trailerSite], such as "youtube". */
    val trailerId: String?,
    val trailerSite: String?,
    val trailerThumbnail: String?,
    val genres: List<String>,
    val tags: List<StoredTag>,
    val studios: List<StoredStudio>,
    val externalLinks: List<StoredLink>,
    val fetchedAt: Instant,
    /** When someone last opened its page. */
    val lastOpenedAt: Instant,
)

/** A tag of a media, and how well it fits: its [rank] is out of 100. */
@Serializable
data class StoredTag(
    val id: Int,
    val name: String,
    val rank: Int?,
    val description: String?,
    /** Whether it gives away something about this media. [isGeneralSpoiler] is about any media. */
    val isMediaSpoiler: Boolean,
    val isGeneralSpoiler: Boolean,
    val isAdult: Boolean,
)

/** A studio that made a media, or with [isMain] off, a producer of it. */
@Serializable
data class StoredStudio(val id: Int, val name: String, val isMain: Boolean, val isAnimationStudio: Boolean)

/** A page about a media, or one that streams it, on another [site]. */
@Serializable
data class StoredLink(
    val url: String,
    val site: String,
    val isStreaming: Boolean,
    val language: String?,
    /** Whether the link is dead. */
    val isDisabled: Boolean,
)

/** A media's card, and its details once they were fetched. */
data class MediaWithDetail(
    @Embedded val media: MediaEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["mediaId"]) val detail: MediaDetailEntity?,
)
