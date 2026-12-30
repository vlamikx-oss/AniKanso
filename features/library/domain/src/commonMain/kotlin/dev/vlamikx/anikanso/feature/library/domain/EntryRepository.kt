// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** One title at a time, with its Library entry, for editing that. An edit is on the device at once, offline too. */
interface EntryRepository {

    /**
     * The media [mediaId] and its entry as this device has them, now and each time they change. Null while the device
     * doesn't know the media, which [load] changes.
     */
    fun title(mediaId: Int): Flow<EditableTitle?>

    /** Fetches the media [mediaId] for [title], ahead of what the app does by itself. A failure is an `AppError`. */
    suspend fun load(mediaId: Int): Result<Unit>

    /**
     * Gives the entry of the media [mediaId] this [status], by the [EntryRules], in place of the [last] pick. Gives null,
     * and changes nothing, when there is no entry.
     */
    suspend fun pickStatus(mediaId: Int, status: MediaListStatus, last: StatusPick?): StatusPick?

    /** Changes the entry of the media [mediaId], if there is one, by the [EntryRules]. */
    suspend fun change(mediaId: Int, change: EntryChange)

    /** Replaces the notes of the entry of the media [mediaId], if there is one. Blank [notes] clear them. */
    suspend fun writeNotes(mediaId: Int, notes: String)

    /** Changes where the entry of the media [mediaId], if there is one, shows. */
    suspend fun changeListing(mediaId: Int, change: ListingChange)

    /**
     * Scores the entry of the media [mediaId] with [shown], in the Viewer's Score format, or clears its score with null.
     * One that shows as [shown] already stays as it is, and nothing happens when there is no entry.
     */
    suspend fun pickScore(mediaId: Int, shown: Double?)

    /** Scores one [section] of the entry with [value], or clears that with 0. The entry's score follows, as the mean. */
    suspend fun pickSectionScore(mediaId: Int, section: String, value: Double)
}

/** A media and what the Viewer has of it. */
data class EditableTitle(
    val media: MediaCard,
    /** Null when it isn't in the Library. */
    val entry: TrackedEntry?,
    /** The entry's score, unscored ones too. Null when it isn't in the Library. */
    val score: EntryScore?,
    /** Empty when it has none, or isn't in the Library. */
    val notes: String,
    /** Null when it isn't in the Library. */
    val listing: EntryListing?,
    val titleLanguage: TitleLanguage,
    /** Whether it is adult and the Viewer has adult content off, so nothing of it may be shown. */
    val hidden: Boolean,
    /** The day it is for the user, which a date is picked from while none is set. */
    val today: LocalDate,
)
