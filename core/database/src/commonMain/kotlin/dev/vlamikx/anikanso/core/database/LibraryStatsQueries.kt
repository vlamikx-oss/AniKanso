// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Query
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import kotlinx.coroutines.flow.Flow

/** What the Stats count in the Library. */
interface LibraryStatsQueries {

    /**
     * Every entry of both types, in no order. The ones of adult media are there too, because AniList's own Stats count
     * them and this gives out no card.
     */
    @Query(
        """
        SELECT media.type, library_entry.status, media.format, media.episodes, media.chapters,
            library_entry.scoreRaw, library_entry.progress, library_entry.rewatches
        FROM library_entry JOIN media ON media.id = library_entry.mediaId
        """,
    )
    fun countedEntries(): Flow<List<CountedEntry>>
}

/** What the Stats count of one entry and its media. */
data class CountedEntry(
    val type: MediaType,
    val status: MediaListStatus,
    val format: MediaFormat?,
    val episodes: Int?,
    val chapters: Int?,
    /** Out of 100. 0 is unscored. */
    val scoreRaw: Int,
    /** The episodes watched or the chapters read. */
    val progress: Int,
    val rewatches: Int,
)
