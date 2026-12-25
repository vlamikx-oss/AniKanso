// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Query
import dev.vlamikx.anikanso.core.model.MediaListStatus
import kotlinx.coroutines.flow.Flow

/** What the lists of the Catalogue show of the Library. It is part of [LibraryDao]. */
interface LibraryStatusQueries {

    /**
     * The status of every entry, in no order. The ones of adult media are there too, because it gives out no card: a list
     * leaves those out itself.
     */
    @Query("SELECT mediaId, status FROM library_entry")
    fun statuses(): Flow<List<EntryStatus>>
}

/** The [status] of the entry of the media [mediaId]. */
data class EntryStatus(val mediaId: Int, val status: MediaListStatus)
