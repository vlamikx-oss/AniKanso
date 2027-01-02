// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert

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
}

/** The DAOs of the notifications, which [AppDatabase] has. */
interface NotificationDaos {
    fun notificationStateDao(): NotificationStateDao

    fun notificationStateWriteDao(): NotificationStateWriteDao
}
