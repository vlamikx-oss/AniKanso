// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** The part of the Viewer's Library that Home needs, as this device has it. Reading it sends no request. */
interface HomeRepository {

    /**
     * The entries being watched or read, now and each time they change, and those of the [held] media whatever their
     * status. Null until the Library has been fetched once.
     */
    fun library(held: Set<Int> = emptySet()): Flow<HomeLibrary?>
}

/** What Home reads of the Library. */
data class HomeLibrary(
    /** Whether the Library has nothing at all, not even a completed title. */
    val isEmpty: Boolean,
    /** In no order. */
    val entries: List<HomeEntry>,
    val titleLanguage: TitleLanguage,
    val scoreFormat: ScoreFormat,
)

/** A Library entry as Home shows it. */
data class HomeEntry(
    val media: MediaCard,
    val status: MediaListStatus,
    val progress: Int,
    /** From 0 to 100, where 0 is unscored. */
    val scoreRaw: Int,
    /** How many episodes of an airing anime have aired so far. Null when that's unknown. */
    val airedEpisodes: Int?,
    /** When AniList last changed it. Null for the oldest entries, whose time AniList doesn't know. */
    val updatedAt: Instant?,
    /** When the Viewer last changed it here, if AniList doesn't have that yet. */
    val editedAt: Instant?,
)
