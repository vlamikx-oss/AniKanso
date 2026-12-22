// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

import kotlin.time.Instant

/** An anime or manga as a list shows it. Every request that returns one fills the same fields; null is unknown. */
data class MediaCard(
    val id: Int,
    val type: MediaType,
    val format: MediaFormat?,
    val status: MediaStatus?,
    val isAdult: Boolean,
    val title: MediaTitle,
    val cover: MediaCover,
    val episodes: Int?,
    val chapters: Int?,
    val volumes: Int?,
    val startYear: Int?,
    /** The average of AniList's users, weighted by AniList, from 1 to 100. */
    val weightedScore: Int?,
    val genres: List<String>,
    val nextAiringEpisode: AiringEpisode?,
)

/** The URLs of a cover, 100, 230 and 460 px wide, and its average [color] as `#rrggbb`. */
data class MediaCover(val medium: String?, val large: String?, val extraLarge: String?, val color: String?)

/** The [episode] that airs at [airingAt]. */
data class AiringEpisode(val episode: Int, val airingAt: Instant)
