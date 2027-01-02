// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlin.time.Instant

/** What the notifications have told the Viewer, for every `data` Layer. */
@Dao
interface NotificationStateDao {

    /** The one row, or null while there is none, as for a Guest. */
    @Query("SELECT * FROM notification_state")
    suspend fun state(): NotificationStateEntity?
}

/** Writes the `notification_state` table, which only `notifications` does (`[AF-ARCH-16]`). */
@Dao
interface NotificationStateWriteDao {

    @Upsert
    suspend fun set(state: NotificationStateEntity)

    /** Notes that the newest items of the Inbox were fetched [at] this time. Without a row it does nothing. */
    @Query("UPDATE notification_state SET inboxFetchedAt = :at")
    suspend fun setInboxFetchedAt(at: Instant)
}

/** The DAOs of the notifications, which [AppDatabase] has. */
interface NotificationDaos {
    fun notificationDao(): NotificationDao

    fun notificationWriteDao(): NotificationWriteDao

    fun notificationStateDao(): NotificationStateDao

    fun notificationStateWriteDao(): NotificationStateWriteDao
}
