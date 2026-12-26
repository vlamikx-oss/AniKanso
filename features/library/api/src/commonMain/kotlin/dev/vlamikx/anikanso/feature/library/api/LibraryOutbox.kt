// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.api

import dev.vlamikx.anikanso.core.model.MediaTitle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Where the Viewer's Pending edits wait until AniList has them (ADR-0066). */
interface LibraryOutbox {

    /**
     * What waits, now and each time that changes. Null when nothing does. A removal counts once it can no longer be undone.
     */
    val pending: Flow<PendingEdits?>

    /**
     * Ends every offer to undo a removal, so that those removals count as [pending] and are sent. For whoever is about to
     * ask what becomes of the changes that wait.
     */
    fun settleRemovals()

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

    /**
     * Does again what the Viewer wanted, as a new edit on top of what AniList has now: the values that lost, the entry
     * that was removed elsewhere, or the removal. It does nothing once another Viewer, or nobody, is logged in.
     */
    suspend fun bringBack(what: SetAside)
}

/**
 * The [count] of Library entries with a Pending edit. The change that waits the longest was made at [oldestEditedAt],
 * and the last one at [lastEditedAt].
 */
data class PendingEdits(val count: Int, val oldestEditedAt: Instant, val lastEditedAt: Instant = oldestEditedAt)

/**
 * How many changes to show as waiting, or 0 until the oldest has waited for a minute by the [clock]: most are sent before
 * that. Every screen that shows it goes by this.
 */
@OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`.
fun LibraryOutbox.waitingChanges(clock: Clock): Flow<Int> = pending.transformLatest { pending ->
    if (pending == null) {
        emit(0)
    } else {
        val left = pending.oldestEditedAt + QuietWait - clock.now()
        if (left > Duration.ZERO) {
            emit(0)
            // Never longer, even if the device's clock was set back since the edit.
            delay(minOf(left, QuietWait))
        }
        emit(pending.count)
    }
}

private val QuietWait = 1.minutes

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

    /**
     * Fields that the Viewer changed here were changed later on another device, and AniList's values stay. The [titles]
     * are those of the entries, each once. There is one such event for a whole flush.
     */
    data class NewerKept(val titles: List<MediaTitle>, val mine: SetAside) : OutboxEvent

    /**
     * The Viewer added this media here, and AniList had an entry of it that this device didn't know. That one stays, and
     * [mine] is what they added and it has otherwise. It is null when nothing of theirs was lost.
     */
    data class AlreadyThere(val mediaId: Int, val title: MediaTitle, val mine: SetAside?) : OutboxEvent

    /** The [entry] was edited here, and it was removed on another device. So it is gone here too. */
    data class RemovedElsewhere(val mediaId: Int, val title: MediaTitle, val entry: SetAside) : OutboxEvent

    /** The Viewer removed the entry of this media here. It was changed later on another device, so it is back. */
    data class DeletionLost(val mediaId: Int, val title: MediaTitle, val deletion: SetAside) : OutboxEvent
}

/** What the Viewer did and the Outbox dropped, for [LibraryOutbox.bringBack]. Only the Outbox can read it. */
interface SetAside
