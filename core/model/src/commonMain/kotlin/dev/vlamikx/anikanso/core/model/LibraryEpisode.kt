// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

import kotlin.time.Instant

/** One [episode] of an anime in the Library, and what its entry and its media say. */
data class LibraryEpisode(
    val mediaId: Int,
    val episode: Int,
    val airingAt: Instant,
    val status: MediaListStatus,
    /** How many episodes the Viewer has watched. */
    val progress: Int,
    val title: MediaTitle,
    /** How many episodes the anime has in all, or null while nobody knows. */
    val episodes: Int?,
    val cover: MediaCover,
    val isAdult: Boolean,
)
