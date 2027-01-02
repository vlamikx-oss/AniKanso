// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.paging.PagingSource
import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/** The items of the Viewer's Inbox, for every `data` Layer. */
@Dao
interface NotificationDao {

    /** All that are stored, the newest first. They include those about adult titles. */
    @Query("SELECT * FROM notification ORDER BY id DESC")
    fun newestFirst(): PagingSource<Int, NotificationEntity>

    /** How many are stored, and the ids at both ends. */
    @Query("SELECT COUNT(*) AS count, MAX(id) AS newestId, MIN(id) AS oldestId FROM notification")
    suspend fun extent(): InboxExtent

    /** The id of the oldest one stored, now and each time that changes. */
    @Query("SELECT MIN(id) FROM notification")
    fun oldestId(): Flow<Int?>
}

/** How much of the Inbox is stored. Without an item it has no ids. */
data class InboxExtent(val count: Int, val newestId: Int?, val oldestId: Int?)

/** Writes the `notification` table, which only `notifications` does (`[AF-ARCH-16]`). */
@Dao
interface NotificationWriteDao {

    @Upsert
    suspend fun upsert(items: List<NotificationEntity>)

    @Query("DELETE FROM notification")
    suspend fun deleteAll()

    /** Deletes all but the newest [count]. */
    @Query("DELETE FROM notification WHERE id NOT IN (SELECT id FROM notification ORDER BY id DESC LIMIT :count)")
    suspend fun keepNewest(count: Int)
}
