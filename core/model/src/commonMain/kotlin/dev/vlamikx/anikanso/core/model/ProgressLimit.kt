// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/** The known total of what progress counts: the episodes of an anime, the chapters of a manga. */
val MediaCard.progressTotal: Int?
    get() = when (type) {
        MediaType.ANIME -> episodes
        MediaType.MANGA -> chapters
    }

/**
 * How far a Library entry of this media can get by now, or null when that's unknown: the [airedEpisodes] of an airing
 * anime, where they're known, and never more than the [progressTotal]. An entry being watched or read that is this far is
 * Caught up.
 */
fun MediaCard.progressLimit(airedEpisodes: Int?): Int? =
    listOfNotNull(airedEpisodes?.takeIf { isAiringAnime }, progressTotal).minOrNull()

/** Whether episodes of this media are coming out. AniList doesn't know when the chapters of a manga do. */
val MediaCard.isAiringAnime: Boolean
    get() = type == MediaType.ANIME && status == MediaStatus.RELEASING

/**
 * How many episodes of an airing anime have aired so far, or null when that's unknown or it isn't airing. The
 * [newestAired] episode the device has stored tells, and without one the card's next episode does.
 */
fun MediaCard.airedEpisodes(newestAired: Int?): Int? =
    if (isAiringAnime) newestAired ?: nextAiringEpisode?.let { it.episode - 1 } else null
