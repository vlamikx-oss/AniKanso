// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.PendingEditEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.zacsweers.metro.Inject
import kotlin.time.Clock
import kotlin.time.Instant

/** One entry's Pending edit as it is being sent. */
internal sealed interface OutgoingEdit {
    val mediaId: Int

    /** AniList's id of the entry, as far as this device knows. */
    val entryId: Int?

    /** What was sent of the entry before without an answer, try by try. AniList may have it, and then it is no Conflict. */
    val unansweredTries: Set<Map<PendingField, String>>

    /** The [entry] was changed, or added. It is as it was on the device when this was read, with its [edits]. */
    class Change(
        val entry: EditableEntry,
        val edits: List<PendingEditEntity>,
        val media: MediaCard,
        override val unansweredTries: Set<Map<PendingField, String>>,
    ) : OutgoingEdit {
        override val mediaId: Int get() = entry.entry.mediaId
        override val entryId: Int? get() = entry.entry.entryId
        val fields: Set<PendingField> get() = edits.map { it.field }.toSet()

        /** Whether this adds an entry that the device knew nothing of. */
        val isAnAdd: Boolean get() = edits.any { it.isOfAnAdd }

        /** Whether [aniLists] is what this add makes. If not, it may be another device's. */
        fun made(aniLists: RemoteLibraryEntry): Boolean = isAnAdd &&
            EditableEntry(aniLists.entry, aniLists.customLists).isJust(edits.associate { it.field to it.value })
    }

    /** The entry was deleted at [editedAt]. AniList last changed it at [knownUpdatedAt], as far as this device knows. */
    class Deletion(
        override val mediaId: Int,
        override val entryId: Int?,
        val editedAt: Instant,
        val knownUpdatedAt: Instant?,
        override val unansweredTries: Set<Map<PendingField, String>>,
    ) : OutgoingEdit
}

/**
 * Reads what the Outbox sends next, and stores what AniList answered (ADR-0066). The Viewer may edit an entry while its
 * edit is on the way. Such a field stays pending, and everything else becomes what AniList has.
 *
 * Whatever stores an answer gives false, and stores nothing, once the Viewer's data was wiped or is someone else's.
 */
@Inject
internal class SentEditStore(
    private val database: AppDatabase,
    private val store: LibraryStore,
    private val pendingEdits: PendingEditStore,
    private val removals: UndoableRemovals,
    private val clock: Clock,
) {
    private val library = database.libraryWriteDao()
    private val dao = database.libraryEditWriteDao()

    /** Whose Library is on the device, or null when it is nobody's. */
    suspend fun viewerId(): Int? = database.viewerDao().id()

    /** The media with a Pending edit, the one that waits the longest first. A removal that can be undone isn't there. */
    suspend fun waiting(): List<Int> = dao.pending().map { it.mediaId }.distinct().filterNot { it in removals }

    /** What the Pending edit of the media [mediaId] is now, about to be sent, or null when there is none. */
    suspend fun next(mediaId: Int): OutgoingEdit? = database.withWriteTransaction {
        // It may have been removed since the batch was read.
        if (mediaId in removals) return@withWriteTransaction null
        val edits = dao.pending(mediaId)
        val deletion = edits.firstOrNull { it.field == PendingField.DELETED }
        val stored = dao.entry(mediaId)
        val tries = pendingEdits.unansweredTries(mediaId)
        when {
            deletion != null -> {
                val base = deletion.base?.let(DeletedEntry::fromJson)
                OutgoingEdit.Deletion(mediaId, base?.entryId, deletion.editedAt, base?.updatedAt, tries)
            }

            edits.isEmpty() || stored == null -> null

            else -> OutgoingEdit.Change(
                EditableEntry(stored.entry, dao.customLists(mediaId).toSet()),
                edits,
                stored.media.toCard(),
                tries,
            ).also { pendingEdits.sending(mediaId, edits.associate { edit -> edit.field to edit.value }) }
        }
    }

    /** AniList took what the [merge] sends of the [sent] change, if anything, and has [aniLists] now. */
    suspend fun changed(
        viewerId: Int,
        sent: OutgoingEdit.Change,
        merge: Merge,
        aniLists: RemoteLibraryEntry,
    ): Boolean = settle(viewerId, sent.mediaId) {
        val there = EditableEntry(aniLists.entry, aniLists.customLists)
        val has = sent.edits.associate { edit ->
            val field = EntryFields.first { it.key == edit.field }
            edit.field to if (edit.field in merge.sent) edit.value else field.read(there)
        }
        replaceSent(sent, merge, aniLists, has::get)
        store.write(viewerId, listOf(aniLists), sync = null)
        if (!merge.unseen && sent.made(aniLists)) aniLists.entry.entryId?.let(pendingEdits::addedHere)
    }

    /**
     * AniList no longer has the entry of the [sent] change, so it goes here too. [onRemoved] gets it as the Viewer had it,
     * unless they deleted it meanwhile.
     */
    suspend fun removedElsewhere(
        viewerId: Int,
        sent: OutgoingEdit.Change,
        onRemoved: (RemovedEntry) -> Unit,
    ): Boolean = settle(viewerId, sent.mediaId) {
        entry(sent.mediaId)?.let { onRemoved(RemovedEntry(viewerId, it, sent.media)) }
        dao.deletePending(sent.mediaId)
        library.delete(listOf(sent.mediaId))
    }

    /**
     * AniList rejected the [sent] change, so the entry is again as AniList has it, which is [aniLists]. That is null when
     * it has none, or one that the app can't read, and then the entry goes back to what it was before the edit.
     */
    suspend fun rejected(
        viewerId: Int,
        sent: OutgoingEdit.Change,
        merge: Merge,
        aniLists: RemoteLibraryEntry?,
    ): Boolean = settle(viewerId, sent.mediaId) {
        if (aniLists != null) {
            replaceSent(sent, merge, aniLists) { null }
            store.write(viewerId, listOf(aniLists), sync = null)
        } else {
            // One that was deleted meanwhile has only its deletion waiting, if anything.
            val current = entry(sent.mediaId) ?: return@settle
            val before = current.withoutEdits(dao.pending(sent.mediaId))
            dao.deletePending(sent.mediaId)
            if (sent.entryId == null) {
                library.delete(listOf(sent.mediaId))
            } else {
                dao.update(before.entry, before.customLists)
            }
        }
    }

    /** AniList no longer has the entry of the [sent] deletion. One that was added again meanwhile is a new one there. */
    suspend fun deleted(viewerId: Int, sent: OutgoingEdit.Deletion): Boolean = settle(viewerId, sent.mediaId) {
        val lists = dao.customLists(sent.mediaId).toSet()
        val addedAgain = dao.entry(sent.mediaId)?.let { it.media.toCard() to EditableEntry(it.entry, lists) }
        dao.deletePending(sent.mediaId)
        if (addedAgain != null) {
            val (media, entry) = addedAgain
            library.delete(listOf(sent.mediaId))
            pendingEdits.add(entry, media)
        }
    }

    /** The [sent] deletion came to nothing, so [aniLists] is back. One added again meanwhile stays as it is. */
    suspend fun notDeleted(viewerId: Int, sent: OutgoingEdit.Deletion, aniLists: RemoteLibraryEntry): Boolean =
        settle(viewerId, sent.mediaId) {
            if (entry(sent.mediaId) == null) dao.deletePending(sent.mediaId)
            store.write(viewerId, listOf(aniLists), sync = null)
        }

    private suspend fun settle(viewerId: Int, mediaId: Int, block: suspend () -> Unit): Boolean =
        database.withWriteTransaction {
            val isTheirs = database.viewerDao().id() == viewerId
            if (isTheirs) {
                block()
                store.answered(mediaId)
                pendingEdits.answered(mediaId)
            }
            isTheirs
        }

    /**
     * Leaves pending only what was edited after [sent] was read. [taken] gives what AniList has of a field that
     * was sent or lost, and null of any other: the next edit of that field goes from there.
     */
    private suspend fun replaceSent(
        sent: OutgoingEdit.Change,
        merge: Merge,
        aniLists: RemoteLibraryEntry,
        taken: (PendingField) -> String?,
    ) {
        val current = entry(sent.mediaId)
        val waiting = dao.pending(sent.mediaId).associateBy { it.field }
        val there = EditableEntry(aniLists.entry, aniLists.customLists)
        val edits = if (current == null) {
            // Deleted meanwhile. An entry that AniList didn't have then left no Pending edit, and now it has it.
            val editedAt = waiting[PendingField.DELETED]?.editedAt ?: clock.now()
            // The Viewer took back their add, and doesn't know of an entry that AniList had before it.
            val isUnseen = merge.unseen || (sent.isAnAdd && !sent.made(aniLists))
            val base = if (isUnseen) null else DeletedEntry.of(there).toJson()
            listOf(PendingEditEntity(sent.mediaId, PendingField.DELETED, base, value = "true", editedAt))
        } else {
            EntryFields.filter { it.read(current) != it.read(sent.entry) }.map { field ->
                val edit = waiting[field.key]
                PendingEditEntity(
                    mediaId = sent.mediaId,
                    field = field.key,
                    base = taken(field.key) ?: edit?.base ?: field.read(there),
                    value = field.read(current),
                    // A field that is back at its old base has no row, and AniList has the new value now.
                    editedAt = edit?.editedAt ?: clock.now(),
                )
            }.filterNot { it.isSettledFor(current, there, wasPending = it.field in waiting) }
        }
        dao.deletePending(sent.mediaId)
        dao.upsertPending(edits)
    }

    private suspend fun entry(mediaId: Int): EditableEntry? =
        dao.entry(mediaId)?.let { EditableEntry(it.entry, dao.customLists(mediaId).toSet()) }
}

/**
 * Whether there is nothing to send of this edit of the [current] entry. AniList has [there], and counts a finished
 * Rewatch by itself, so its count is sent only when the Viewer typed another one.
 */
private fun PendingEditEntity.isSettledFor(
    current: EditableEntry,
    there: EditableEntry,
    wasPending: Boolean,
): Boolean {
    val aniListCounts = field == PendingField.REWATCHES && current.finishesRewatchFrom(there.entry.status)
    return if (aniListCounts) {
        !wasPending || current.entry.rewatches == there.entry.rewatches + 1
    } else {
        value == base
    }
}
