// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat

/**
 * What the device knows of a media in the Viewer's Library: its [entry], or null when it isn't in it. Until the Library
 * [isFetched] nobody knows whether AniList has one.
 */
data class MediaTracking(val entry: TrackedEntry?, val isFetched: Boolean)

/** The Library entry of a media. */
data class TrackedEntry(
    val status: MediaListStatus,
    /** The episodes watched or the chapters read. */
    val progress: Int,
    /** From 0 to 100, where 0 is unscored. */
    val scoreRaw: Int,
    /** What the Viewer scores in. */
    val scoreFormat: ScoreFormat,
    /** How many episodes of an airing anime have aired so far. Null when that's unknown. */
    val airedEpisodes: Int?,
)
