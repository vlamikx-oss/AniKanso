// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlin.time.Instant

/** What the notifications have told the Viewer. The table has one row, which a login starts anew (ADR-0075). */
@Entity(tableName = "notification_state")
data class NotificationStateEntity(
    /** Every episode that aired up to then was posted, or never will be. */
    val postedThrough: Instant,
    /** When the Viewer last opened the Inbox, or logged in. What came before it isn't new. */
    val seenAt: Instant,
    /** When the newest items of the Inbox were last fetched, or null until they were. */
    val inboxFetchedAt: Instant?,
    @PrimaryKey val id: Int = ONLY_ID,
) {
    private companion object {
        const val ONLY_ID = 0
    }
}
