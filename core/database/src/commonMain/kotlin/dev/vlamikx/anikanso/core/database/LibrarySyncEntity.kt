// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlin.time.Instant

/** How far the Library is in step with AniList. The table has one row, or none until the Library was fetched once. */
@Entity(tableName = "library_sync")
data class LibrarySyncEntity(
    /**
     * Every change up to this `updatedAt`, by AniList's clock, is stored. It is the newest one seen, or a little before
     * it after a full fetch. Null while the Library is empty.
     */
    val newestUpdatedAt: Instant?,
    /** When the last full fetch that got to its end began, or the very first one. */
    val lastFullFetchAt: Instant,
    @PrimaryKey val id: Int = ONLY_ID,
) {
    private companion object {
        const val ONLY_ID = 0
    }
}
