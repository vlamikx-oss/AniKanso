// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert

/** Reads and writes what an edit changes: one entry, and its Pending edit. Only `library` does (`[AF-ARCH-16]`). */
@Dao
abstract class LibraryEditWriteDao {

    /** The entry of the media [mediaId], also of an adult one, or null when it isn't in the Library. */
    @Transaction
    @Query("SELECT * FROM library_entry WHERE mediaId = :mediaId")
    abstract suspend fun entry(mediaId: Int): LibraryEntryWithMedia?

    /** The names of the Custom lists that the entry of the media [mediaId] is in. */
    @Query("SELECT listName FROM custom_list_membership WHERE mediaId = :mediaId")
    abstract suspend fun customLists(mediaId: Int): List<String>

    /** What the search reads of the media [mediaId], or null when it isn't in the Library. */
    @Query("SELECT * FROM library_media WHERE mediaId = :mediaId")
    abstract suspend fun searched(mediaId: Int): LibraryMediaEntity?

    /** The genres of the media [mediaId], if it is in the Library. */
    @Query("SELECT genre FROM library_media_genre WHERE mediaId = :mediaId")
    abstract suspend fun genres(mediaId: Int): List<String>

    /** Stores what an edit changed of an entry: its row and its Custom lists. What the search reads stays. */
    @Transaction
    open suspend fun update(entry: LibraryEntryEntity, customLists: Set<String>) {
        upsertEntry(entry)
        deleteMemberships(entry.mediaId)
        insertMemberships(customLists.map { CustomListMembershipEntity(it, entry.mediaId) })
    }

    /** The fields of every Pending edit, the one that waits the longest first. */
    @Query("SELECT * FROM pending_edit ORDER BY editedAt, mediaId")
    abstract suspend fun pending(): List<PendingEditEntity>

    /** The fields of the Pending edit of the media [mediaId]. */
    @Query("SELECT * FROM pending_edit WHERE mediaId = :mediaId")
    abstract suspend fun pending(mediaId: Int): List<PendingEditEntity>

    @Upsert
    abstract suspend fun upsertPending(edits: List<PendingEditEntity>)

    @Query("DELETE FROM pending_edit WHERE mediaId = :mediaId AND field IN (:fields)")
    abstract suspend fun deletePending(mediaId: Int, fields: List<PendingField>)

    @Query("DELETE FROM pending_edit WHERE mediaId = :mediaId")
    abstract suspend fun deletePending(mediaId: Int)

    @Upsert
    protected abstract suspend fun upsertEntry(entry: LibraryEntryEntity)

    @Insert
    protected abstract suspend fun insertMemberships(memberships: List<CustomListMembershipEntity>)

    @Query("DELETE FROM custom_list_membership WHERE mediaId = :mediaId")
    protected abstract suspend fun deleteMemberships(mediaId: Int)
}
