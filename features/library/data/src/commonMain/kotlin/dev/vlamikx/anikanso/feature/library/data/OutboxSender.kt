// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.network.ServerClock
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.data.LibraryRemoteDataSource.Companion.PER_PAGE
import dev.zacsweers.metro.Inject
import kotlin.time.Duration

/**
 * Sends the Pending edits to AniList, the one that waits the longest first (ADR-0066). It reads up to 50 entries as
 * AniList has them with one request, and then changes each with one more, until nothing is left that can be sent.
 *
 * A failure that would stop the next request too ends it. An edit that AniList rejects is dropped, and any other that
 * fails stays for the next flush.
 *
 * What was changed elsewhere meanwhile stays, unless the Viewer changed the same field later ([mergeWith]). An entry that
 * was removed elsewhere goes here too.
 */
@Inject
internal class OutboxSender(
    private val remote: LibraryRemoteDataSource,
    private val store: SentEditStore,
    private val serverClock: ServerClock,
) {

    /** Sends what waits in [lane], and calls [onEvent] with what the Viewer should hear of, entry by entry. */
    suspend fun send(lane: Lane, onEvent: (OutboxEvent) -> Unit): FlushOutcome {
        val passed = mutableSetOf<Int>()
        while (true) {
            val batch = (store.waiting() - passed).take(PER_PAGE)
            if (batch.isEmpty()) return if (store.waiting().isEmpty()) FlushOutcome.Done else FlushOutcome.SomeLeft

            // An edit waits only for a Viewer, so without one it was wiped just now.
            val flush = Flush(store.viewerId() ?: return FlushOutcome.NotLoggedIn, lane, onEvent)
            // AniList gives nothing of a Library to a Session that lapsed, and the request isn't even sent.
            val found = remote.entriesOf(flush.viewerId, batch, lane)
                .getOrElse { return it.stopsTheFlush() ?: FlushOutcome.SomeLeft.also { _ -> it.logged("The read") } }
            for (mediaId in batch) {
                when (val end = flush.send(mediaId, found)) {
                    EntryEnd.Answered -> Unit
                    EntryEnd.Passed -> passed += mediaId
                    is EntryEnd.Stopped -> return end.outcome
                }
            }
        }
    }

    private inner class Flush(val viewerId: Int, val lane: Lane, val onEvent: (OutboxEvent) -> Unit) {

        /** How far AniList's clock is ahead of the device's. The read has just told, so it is known. */
        private val clockOffset: Duration get() = serverClock.offset ?: Duration.ZERO

        /** Sends the Pending edit of the media [mediaId], of which AniList had what is in [found] a moment ago. */
        suspend fun send(mediaId: Int, found: FoundEntries): EntryEnd {
            val aniLists = found.entries.onePerMedia().firstOrNull { it.entry.mediaId == mediaId }
            return when (val edit = store.next(mediaId)) {
                null -> EntryEnd.Passed

                is OutgoingEdit.Deletion -> {
                    val entryId = aniLists?.entry?.entryId ?: edit.entryId
                    when {
                        entryId == null || mediaId !in found.mediaIds -> end(store.deleted(viewerId, edit))
                        aniLists != null && edit.losesTo(aniLists, clockOffset) -> keep(edit, aniLists)
                        else -> delete(edit, entryId, aniLists)
                    }
                }

                is OutgoingEdit.Change ->
                    if (edit.entryId != null && mediaId !in found.mediaIds) {
                        removedElsewhere(edit)
                    } else {
                        change(edit, aniLists)
                    }
            }
        }

        private suspend fun change(edit: OutgoingEdit.Change, aniLists: RemoteLibraryEntry?): EntryEnd {
            // There is nothing to compare with in a new entry, nor in one that the app can't read.
            val merge = aniLists?.let { edit.mergeWith(it, clockOffset) } ?: Merge(edit.fields)
            val lost = merge.lost.takeIf { it.isNotEmpty() }?.let {
                OutboxEvent.NewerKept(listOf(edit.media.title), LostValues(viewerId, mapOf(edit.mediaId to it)))
            }
            if (aniLists != null && merge.sent.isEmpty()) {
                return end(store.changed(viewerId, edit, merge, aniLists), lost)
            }
            val save = EntrySave(aniLists?.entry?.entryId ?: edit.entryId, edit.entry, merge.sent)
            return remote.save(save, lane).fold(
                onSuccess = { end(store.changed(viewerId, edit, merge, it), lost) },
                onFailure = { error ->
                    when {
                        error is AppError.Validation.InvalidId && save.entryId != null -> removedElsewhere(edit)

                        error is AppError.Validation -> {
                            error.logged("A change")
                            end(
                                store.rejected(viewerId, edit, aniLists),
                                OutboxEvent.Rejected(edit.mediaId, edit.media.title),
                            )
                        }

                        else -> passedOrStopped(error)
                    }
                },
            )
        }

        /** Adding it back isn't what the Viewer asked for, so that is only offered. */
        private suspend fun removedElsewhere(edit: OutgoingEdit.Change): EntryEnd {
            store.removedElsewhere(viewerId, edit)
                ?.let { onEvent(OutboxEvent.RemovedElsewhere(edit.mediaId, edit.media.title, it)) }
            return EntryEnd.Answered
        }

        private suspend fun keep(edit: OutgoingEdit.Deletion, aniLists: RemoteLibraryEntry): EntryEnd = end(
            store.notDeleted(viewerId, edit, aniLists),
            OutboxEvent.DeletionLost(edit.mediaId, aniLists.media.title, LostDeletion(viewerId, edit.mediaId)),
        )

        private suspend fun delete(
            edit: OutgoingEdit.Deletion,
            entryId: Int,
            aniLists: RemoteLibraryEntry?,
        ): EntryEnd = remote.delete(entryId, lane).fold(
            onSuccess = { end(store.deleted(viewerId, edit)) },
            onFailure = { error ->
                when {
                    // Somebody else was faster.
                    error is AppError.Validation.InvalidId -> end(store.deleted(viewerId, edit))

                    error is AppError.Validation.Other && aniLists != null -> {
                        error.logged("A deletion")
                        end(
                            store.notDeleted(viewerId, edit, aniLists),
                            OutboxEvent.Rejected(edit.mediaId, aniLists.media.title),
                        )
                    }

                    else -> passedOrStopped(error)
                }
            },
        )

        /** AniList has answered, and the answer is [stored], unless the Viewer's data was wiped meanwhile. */
        private suspend fun end(stored: Boolean, event: OutboxEvent? = null): EntryEnd {
            if (!stored) return EntryEnd.Stopped(FlushOutcome.NotLoggedIn)
            event?.let { onEvent(it) }
            return EntryEnd.Answered
        }

        private fun passedOrStopped(error: Throwable): EntryEnd {
            error.stopsTheFlush()?.let { return EntryEnd.Stopped(it) }
            error.logged("An edit")
            return EntryEnd.Passed
        }
    }

    /** What came of one entry. */
    private sealed interface EntryEnd {
        /** AniList has the edit, or has rejected it. */
        data object Answered : EntryEnd

        /** Its edit, if there still is one, stays for the next flush. */
        data object Passed : EntryEnd

        /** The other entries can't be sent now either. */
        class Stopped(val outcome: FlushOutcome) : EntryEnd
    }
}

/** How the flush ends when this failure would meet every other request too, or null when it is about one alone. */
private fun Throwable.stopsTheFlush(): FlushOutcome? = when (this) {
    is AppError.Network -> FlushOutcome.Offline

    is AppError.NotAnswering -> FlushOutcome.NotAnswering

    is AppError.TokenRefused -> FlushOutcome.NotLoggedIn

    // To the Outbox every 5xx is temporary (ADR-0073).
    is AppError.Http -> FlushOutcome.NotAnswering.takeIf { code >= SERVER_ERROR }

    else -> null
}

private fun Throwable.logged(what: String) = log.w(this) { "$what of the Outbox failed" }

private const val SERVER_ERROR = 500

private val log = Logger.withTag("Outbox")
