// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.api

import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** When the episodes of the Library's anime air, as far as the device knows (ADR-0075). */
interface AiringEpisodes {

    /**
     * The episodes that aired since yesterday or air within a week, in the order they air, now and each time one of them
     * or its Library entry changes. It doesn't change as time goes by. Those of adult titles are there only while the
     * Viewer shows adult content, and a Guest has none.
     */
    val episodes: Flow<List<LibraryEpisode>>
}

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
