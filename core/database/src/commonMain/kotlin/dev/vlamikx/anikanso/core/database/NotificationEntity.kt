// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import dev.vlamikx.anikanso.core.model.InboxItemType
import kotlin.time.Instant

/**
 * One item of the Viewer's Inbox (ADR-0075). The cards of what it is about are in `media` and `person`. Each [type]
 * fills only the columns that AniList gives for it.
 */
@Entity(tableName = "notification")
data class NotificationEntity(
    /** AniList's id. A newer item has a higher one. */
    @PrimaryKey val id: Int,
    val type: InboxItemType,
    val createdAt: Instant,
    /** The title it is about. AniList may no longer have it, so it can be missing from `media`. */
    val mediaId: Int? = null,
    /** The episode that aired. */
    val episode: Int? = null,
    /** Why a title was changed, merged or deleted, in the words of who did it. */
    val reason: String? = null,
    /** The titles that are gone after a merge or a deletion. */
    val deletedTitles: List<String> = emptyList(),
    /** What AniList decided on a submission, as it writes it: it gives no list of the values. */
    val submissionStatus: String? = null,
    /** What a moderator wrote about a submission. */
    val notes: String? = null,
    /** The title that a submission wanted to add. One that changes a title has none. */
    val submittedTitle: String? = null,
    val staffId: Int? = null,
    val characterId: Int? = null,
)
