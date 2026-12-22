// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/** The known total of what progress counts: the episodes of an anime, the chapters of a manga. */
val MediaCard.total: Int?
    get() = when (type) {
        MediaType.ANIME -> episodes
        MediaType.MANGA -> chapters
    }

/**
 * How far a Library entry of this media can get by now, or null when that's unknown: the [airedEpisodes] of an airing
 * anime, where they're known, else the [total]. An entry being watched or read that is this far is Caught up.
 */
fun MediaCard.progressLimit(airedEpisodes: Int?): Int? = airedEpisodes?.takeIf { isAiringAnime } ?: total

/** Whether episodes of this media are coming out. AniList doesn't know when the chapters of a manga do. */
val MediaCard.isAiringAnime: Boolean
    get() = type == MediaType.ANIME && status == MediaStatus.RELEASING
