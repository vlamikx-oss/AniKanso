// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlinx.coroutines.flow.Flow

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
}

/** A media and what the Viewer has of it. */
data class EditableTitle(
    val media: MediaCard,
    /** Null when it isn't in the Library. */
    val entry: TrackedEntry?,
    val titleLanguage: TitleLanguage,
    /** Whether it is adult and the Viewer has adult content off, so nothing of it may be shown. */
    val hidden: Boolean,
)
