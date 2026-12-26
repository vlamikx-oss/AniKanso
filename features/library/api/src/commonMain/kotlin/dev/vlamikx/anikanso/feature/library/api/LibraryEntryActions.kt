// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.api

import dev.vlamikx.anikanso.core.model.MediaListStatus
import kotlinx.coroutines.flow.Flow

/**
 * Changes the Viewer's Library from any Feature. A change is on the device at once, as part of the entry's Pending edit,
 * so it works offline and with a lapsed Session.
 */
interface LibraryEntryActions {

    /** The media whose removal [undoRemove] can still undo, now and each time that changes. */
    val undoable: Flow<Set<Int>>

    /** Counts one more episode or chapter of the media [mediaId], by the Library's rules, and says what came of it. */
    suspend fun incrementProgress(mediaId: Int): IncrementResult

    /**
     * Adds the media [mediaId] with this [status], by the Library's rules, and gives whether it did. It doesn't when there
     * is an entry already, when the device has no card of the media, or when nobody is logged in.
     */
    suspend fun add(mediaId: Int, status: MediaListStatus): Boolean

    /**
     * Takes back an [add] of the media [mediaId]. It removes only an entry that this add created: when AniList turns out to
     * have had one, or that can't be told, the entry stays.
     */
    suspend fun undoAdd(mediaId: Int)

    /**
     * Removes the entry of the media [mediaId]. One that AniList never got leaves nothing behind.
     *
     * With [undoable], [undoRemove] can bring it back, and AniList isn't told before [settleRemove]. Call that once the
     * Viewer is no longer offered the undo. If the app ends first, the entry stays removed.
     */
    suspend fun remove(mediaId: Int, undoable: Boolean = false)

    /** Puts the entry back as it was before an undoable [remove], with what waited to be sent of it. */
    suspend fun undoRemove(mediaId: Int)

    /** Lets the Outbox send the removal. After that, or without an undoable [remove], [undoRemove] does nothing. */
    fun settleRemove(mediaId: Int)
}

/** What [LibraryEntryActions.incrementProgress] did. */
sealed interface IncrementResult {

    /** The entry is being watched or read, one further than before. */
    data object Progressed : IncrementResult

    /** That was the last one, so the entry is completed. [scored] is whether the Viewer has scored it. */
    data class Completed(val scored: Boolean) : IncrementResult

    /** Nothing changed: it isn't in the Library, nothing more of it is out, or nobody is logged in. */
    data object Unchanged : IncrementResult
}
