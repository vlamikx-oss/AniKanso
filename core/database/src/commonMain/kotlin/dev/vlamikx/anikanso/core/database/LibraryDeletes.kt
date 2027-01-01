// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Query

/** The part of [SessionDataDao] that deletes the Library, on top of the one for the Favourites. */
abstract class LibraryDeletes : FavouriteDeletes() {

    /** The rows about each entry go with it. */
    @Query("DELETE FROM library_entry")
    protected abstract suspend fun deleteLibraryEntries()

    @Query("DELETE FROM library_sync")
    protected abstract suspend fun deleteLibrarySync()

    @Query("DELETE FROM pending_edit")
    protected abstract suspend fun deletePendingEdits()

    @Query("DELETE FROM airing_schedule")
    protected abstract suspend fun deleteAiringSchedule()
}
