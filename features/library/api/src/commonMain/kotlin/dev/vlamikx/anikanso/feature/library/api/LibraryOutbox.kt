// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.api

import dev.vlamikx.anikanso.core.model.MediaTitle
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** Where the Viewer's Pending edits wait until AniList has them (ADR-0066). */
interface LibraryOutbox {

    /** What waits, now and each time that changes. Null when nothing does. */
    val pending: Flow<PendingEdits?>

    /** What became of an edit that the Viewer should hear of. An event that nobody collects is lost. */
    val events: Flow<OutboxEvent>

    /**
     * Sends every Pending edit to AniList, and says how that ended. It sends nothing unless a Viewer is logged in.
     *
     * There is one flush at a time: whoever asks during another waits for that one, which also sends what was edited
     * meanwhile. When [someoneWaits], it goes before the app's automatic requests, and so does what is left of a flush
     * that runs already (ADR-0073). Whoever stops waiting doesn't stop the flush.
     */
    suspend fun flush(someoneWaits: Boolean = false): FlushOutcome
}

/**
 * The [count] of Library entries with a Pending edit. The change that waits the longest was made at [oldestEditedAt],
 * and the last one at [lastEditedAt].
 */
data class PendingEdits(val count: Int, val oldestEditedAt: Instant, val lastEditedAt: Instant = oldestEditedAt)

/** How [LibraryOutbox.flush] ended. What it didn't send still waits. */
enum class FlushOutcome {
    /** Nothing is left to send. */
    Done,

    /** Some edits, or all, failed in a way that waiting may not mend. The next flush tries them again. */
    SomeLeft,

    /** There is no network. */
    Offline,

    /** AniList is down or overloaded. */
    NotAnswering,

    /** Nobody is logged in, or AniList no longer accepts the login. */
    NotLoggedIn,
}

/** What [LibraryOutbox.events] tells. */
sealed interface OutboxEvent {

    /** AniList refused the Viewer's edit of this media, so its entry is again as AniList has it. */
    data class Rejected(val mediaId: Int, val title: MediaTitle) : OutboxEvent
}
