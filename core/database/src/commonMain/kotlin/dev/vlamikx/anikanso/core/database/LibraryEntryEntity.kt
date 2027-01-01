// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import dev.vlamikx.anikanso.core.model.MediaListStatus
import kotlin.time.Instant

/**
 * One anime or manga in the Viewer's Library, as AniList has it, with its Pending edit on top. Its media is a
 * row of `media`, and what the Library searches and filters by is in `library_media` and `library_media_genre`. Those
 * rows, the ones of its Custom lists in `custom_list_membership` and its episodes in `airing_schedule` are deleted with
 * this one.
 */
@Entity(tableName = "library_entry")
data class LibraryEntryEntity(
    @PrimaryKey val mediaId: Int,
    /** AniList's id of the entry, which is not the media's. Null until AniList has an entry that was added here. */
    val entryId: Int?,
    val status: MediaListStatus,
    /** Out of 100, whatever the Viewer's Score format. 0 is unscored. */
    val scoreRaw: Int,
    /** The episodes watched or the chapters read. */
    val progress: Int,
    val progressVolumes: Int,
    /** How often it was watched or read again. */
    val rewatches: Int,
    /** Kept as AniList has it. The app never changes it. */
    val priority: Int,
    val private: Boolean,
    val notes: String?,
    /** Whether only its Custom lists show it. */
    val hiddenFromStatusLists: Boolean,
    /** The score of each section, such as "Story", in the Viewer's order. */
    val advancedScores: Map<String, Double>,
    /** The day it was started. Any part of it may be unknown, and so may any of the day it was completed. */
    val startedYear: Int?,
    val startedMonth: Int?,
    val startedDay: Int?,
    val completedYear: Int?,
    val completedMonth: Int?,
    val completedDay: Int?,
    /** Null for the oldest entries, whose time AniList doesn't know. */
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
