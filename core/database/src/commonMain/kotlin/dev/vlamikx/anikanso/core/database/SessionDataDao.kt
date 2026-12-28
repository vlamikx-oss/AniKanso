// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction

/**
 * What a login and a logout delete, in one transaction each, whichever Feature owns the table (ADR-0067). `auth` calls
 * it. `SessionDataDaoTest` fails on a table that is neither wiped nor listed there as the Catalogue's.
 */
@Dao
abstract class SessionDataDao {

    /**
     * The logout wipe: deletes the Viewer's data, the paged lists that were fetched for them, and the adult media only
     * a Viewer sees.
     */
    @Transaction
    open suspend fun wipe() {
        deleteViewer()
        deleteViewerStats()
        deleteLibraryEntries()
        deleteLibrarySync()
        deletePendingEdits()
        deleteFavourites()
        deleteFavouriteSyncs()
        deleteAdultMedia()
        deletePagedLists()
    }

    /** The login reset: deletes the paged lists alone, because a Guest's lack adult content. */
    @Transaction
    open suspend fun resetLists() {
        deletePagedLists()
    }

    private suspend fun deletePagedLists() {
        deletePagedListItems()
        deleteRemoteKeys()
    }

    @Query("DELETE FROM viewer")
    protected abstract suspend fun deleteViewer()

    @Query("DELETE FROM snapshot WHERE `key` = '$VIEWER_STATS_KEY'")
    protected abstract suspend fun deleteViewerStats()

    @Query("DELETE FROM media WHERE isAdult = 1")
    protected abstract suspend fun deleteAdultMedia()

    @Query("DELETE FROM paged_list_item")
    protected abstract suspend fun deletePagedListItems()

    @Query("DELETE FROM remote_keys")
    protected abstract suspend fun deleteRemoteKeys()

    /** The rows about each entry go with it. */
    @Query("DELETE FROM library_entry")
    protected abstract suspend fun deleteLibraryEntries()

    @Query("DELETE FROM library_sync")
    protected abstract suspend fun deleteLibrarySync()

    @Query("DELETE FROM pending_edit")
    protected abstract suspend fun deletePendingEdits()

    @Query("DELETE FROM favourite")
    protected abstract suspend fun deleteFavourites()

    @Query("DELETE FROM favourite_sync")
    protected abstract suspend fun deleteFavouriteSyncs()
}
