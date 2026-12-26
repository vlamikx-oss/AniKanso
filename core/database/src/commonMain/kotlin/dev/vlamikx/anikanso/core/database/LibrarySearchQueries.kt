// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Query
import androidx.room3.Transaction
import dev.vlamikx.anikanso.core.model.MediaType
import kotlinx.coroutines.flow.Flow

/** What the Library's search reads. It is part of [LibraryDao]. */
interface LibrarySearchQueries {

    /**
     * The entries of the [type] that match all of this, in no order, whatever their status, and also the ones that only
     * their Custom lists show. Without [showAdult] the ones of adult media are left out.
     *
     * Their [LibraryMediaEntity.searchText] matches each of the [patterns], a JSON array of `LIKE` patterns that escape
     * with a backslash. They have every genre of [genres], a JSON array too, and none of [excludedGenres].
     */
    @Transaction
    @Query(
        """
        SELECT library_entry.* FROM library_entry JOIN media ON media.id = library_entry.mediaId
            JOIN library_media ON library_media.mediaId = library_entry.mediaId
        WHERE media.type = :type AND (media.isAdult = 0 OR :showAdult)
            AND NOT EXISTS (
                SELECT 1 FROM json_each(:patterns) AS pattern
                WHERE library_media.searchText NOT LIKE pattern.value ESCAPE '\'
            )
            AND NOT EXISTS (
                SELECT 1 FROM json_each(:genres) AS wanted
                WHERE wanted.value NOT IN (
                    SELECT genre FROM library_media_genre WHERE library_media_genre.mediaId = library_entry.mediaId
                )
            )
            AND NOT EXISTS (
                SELECT 1 FROM library_media_genre
                WHERE library_media_genre.mediaId = library_entry.mediaId
                    AND library_media_genre.genre IN (:excludedGenres)
            )
        """,
    )
    fun search(
        type: MediaType,
        patterns: String,
        genres: String,
        excludedGenres: Set<String>,
        showAdult: Boolean,
    ): Flow<List<LibraryEntryWithMedia>>

    /** Every genre that an entry of the [type] has, from A to Z. */
    @Query(
        """
        SELECT DISTINCT library_media_genre.genre FROM library_media_genre
            JOIN media ON media.id = library_media_genre.mediaId
        WHERE media.type = :type AND (media.isAdult = 0 OR :showAdult)
        ORDER BY library_media_genre.genre
        """,
    )
    fun genres(type: MediaType, showAdult: Boolean): Flow<List<String>>
}
