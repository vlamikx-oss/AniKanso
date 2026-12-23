// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import kotlin.time.Instant

/**
 * One [field] of a Pending edit: a Library entry has a row for each field that AniList doesn't have yet (ADR-0066).
 * `library_entry` already has the [value]. The rows outlive a deleted entry, so nothing deletes them with it.
 */
@Entity(tableName = "pending_edit", primaryKeys = ["mediaId", "field"])
data class PendingEditEntity(
    val mediaId: Int,
    val field: PendingField,
    /** What AniList had when the edit began, as JSON. Null when it had no entry. */
    val base: String?,
    /** What the Viewer chose, as JSON. */
    val value: String,
    /** When the Viewer last changed it, by the device's clock. */
    val editedAt: Instant,
)

/** What of a Library entry an edit can change. The database has these names, so renaming one takes a migration. */
enum class PendingField {
    STATUS,
    SCORE_RAW,
    PROGRESS,
    PROGRESS_VOLUMES,
    REWATCHES,
    PRIVATE,
    NOTES,
    HIDDEN_FROM_STATUS_LISTS,

    /** All of the entry's Custom lists together. */
    CUSTOM_LISTS,

    /** The scores of all the sections together. */
    ADVANCED_SCORES,
    STARTED_ON,
    COMPLETED_ON,

    /** The whole entry is to be deleted. It is the only row of its entry, and its base is all that AniList had. */
    DELETED,
}
