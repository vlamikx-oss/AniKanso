// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.api

/**
 * Changes the Viewer's Library from any Feature. A change is on the device at once, as part of the entry's Pending edit,
 * so it works offline and with a lapsed Session.
 */
interface LibraryEntryActions {

    /** Counts one more episode or chapter of the media [mediaId], by the Library's rules, and says what came of it. */
    suspend fun incrementProgress(mediaId: Int): IncrementResult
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
