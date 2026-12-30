// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/** What the edit sheet shows of one entry besides its row. It is part of [LibraryDao]. */
interface LibraryEntryQueries {

    /** The names of the Custom lists that the entry of the media [mediaId] is in, in no order. */
    @Query("SELECT listName FROM custom_list_membership WHERE mediaId = :mediaId")
    fun customListsOf(mediaId: Int): Flow<List<String>>
}
