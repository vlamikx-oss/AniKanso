// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibraryEntryRows
import dev.vlamikx.anikanso.core.database.LibraryMediaEntity
import dev.vlamikx.anikanso.core.database.PendingEditEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Makes the Viewer's edits: each goes to the entry's own tables, and what AniList doesn't have yet to its Pending edit,
 * in one transaction (ADR-0066). An entry has one Pending edit, which every further edit merges into.
 */
@SingleIn(AppScope::class)
@Inject
internal class PendingEditStore(private val database: AppDatabase, private val clock: Clock) {

    private val library = database.libraryWriteDao()
    private val dao = database.libraryEditWriteDao()

    /**
     * The media whose edit was sent, and nobody knows whether AniList took it: no answer came, or none yet. Each has the
     * values of every such try, as JSON.
     */
    private val unanswered = MutableStateFlow(emptyMap<Int, Set<Map<PendingField, String>>>())

    /** The Pending edit of the media [mediaId] is about to be sent, with these [values]. */
    fun sending(mediaId: Int, values: Map<PendingField, String>) =
        unanswered.update { it + (mediaId to unansweredTries(mediaId) + setOf(values)) }

    /** What was sent of the media [mediaId], try by try, since AniList last answered. It may have any of them. */
    fun unansweredTries(mediaId: Int): Set<Map<PendingField, String>> = unanswered.value[mediaId].orEmpty()

    /** AniList has answered the edit of the media [mediaId], and the answer is stored. */
    fun answered(mediaId: Int) = unanswered.update { it - mediaId }

    /** AniList's ids of the entries that are in the Library only because of an add here. [undoAdd] deletes no other. */
    private val fromAdds = MutableStateFlow(emptySet<Int>())

    /** AniList has the entry [entryId] because it was added here. */
    fun addedHere(entryId: Int) = fromAdds.update { it + entryId }

    /** The Viewer leaves. What they sent says nothing about the next one's Library. */
    fun forgetUnanswered() = unanswered.update { emptyMap() }

    /**
     * Stores [edited] in place of the entry of the same media, which has to be there. A field that is back at what
     * AniList has isn't pending any more, unless AniList may have taken the edit without the app hearing of it.
     */
    suspend fun save(edited: EditableEntry) = database.withWriteTransaction {
        val mediaId = edited.entry.mediaId
        val current = checkNotNull(entry(mediaId)) { "The media $mediaId isn't in the Library." }
        val waiting = dao.pending(mediaId)
        val bases = waiting.associate { it.field to it.base }
        val aniLists = current.withoutEdits(waiting)
        // AniList counts it too, if it knows of the Rewatch. Sending the count as well would count it twice, or look
        // like a Conflict. A Rewatch that was only picked by mistake doesn't count, so then the count is sent.
        val aniListAddsOne = current.entry.entryId != null &&
            edited.finishesRewatchFrom(current.entry.status) &&
            edited.finishesRewatchFrom(aniLists.entry.status)
        val aniListCounts = aniListAddsOne && edited.entry.rewatches == current.entry.rewatches + 1
        val staysUncounted = aniListAddsOne && edited.entry.rewatches == current.entry.rewatches
        val now = clock.now()
        val edits = EntryFields
            .filter {
                it.read(edited) != it.read(current) || (staysUncounted && it.key == PendingField.REWATCHES)
            }
            .filterNot { aniListCounts && it.key == PendingField.REWATCHES }
            .map { field ->
                val base = if (field.key in bases) {
                    bases[field.key]
                } else {
                    field.read(aniLists).takeIf { current.entry.entryId != null }
                }
                PendingEditEntity(mediaId, field.key, base, field.read(edited), now)
            }
        // A count typed after AniList was left to add one is sent even if it is the old one, or AniList would add it.
        val replacesAniListsCount = edited.finishesRewatchFrom(aniLists.entry.status)
        val (undone, changed) = edits.partition {
            it.value == it.base && !(replacesAniListsCount && it.field == PendingField.REWATCHES)
        }
        if (mediaId in unanswered.value) {
            dao.upsertPending(edits)
        } else {
            dao.deletePending(mediaId, undone.map { it.field })
            dao.upsertPending(changed)
        }
        dao.update(edited.entry, edited.customLists)
    }

    /**
     * Adds an entry of [media], and gives whether it did: one that is there stays as it is. Adding back an entry whose
     * deletion AniList doesn't know of edits the one it still has.
     */
    suspend fun add(added: EditableEntry, media: MediaCard): Boolean = database.withWriteTransaction {
        val mediaId = added.entry.mediaId
        if (entry(mediaId) != null) return@withWriteTransaction false

        val aniLists = dao.pending(mediaId).firstOrNull { it.field == PendingField.DELETED }
            ?.base?.let(DeletedEntry::fromJson)
        val now = clock.now()
        val edits = EntryFields.map { field ->
            PendingEditEntity(mediaId, field.key, aniLists?.fields?.get(field.key), field.read(added), now)
        }
        dao.deletePending(mediaId)
        dao.upsertPending(
            if (aniLists == null) edits.filterNot(added::leavesOut) else edits.filter { it.value != it.base },
        )
        library.upsert(listOf(added.identifiedAs(aniLists, now).toRows(media)))
        // The Viewer had deleted that one, so undoing the add deletes it again.
        aniLists?.entryId?.let(::addedHere)
        true
    }

    /**
     * Deletes the entry of the media [mediaId], and gives what was stored of it, or null when there was none. One that
     * AniList can't have leaves nothing to send. An add that a Sync has since found an entry for has no base: the flush
     * then tells the Viewer of that entry instead of deleting it.
     */
    suspend fun delete(mediaId: Int): RemovedRows? = database.withWriteTransaction {
        val viewerId = database.viewerDao().id() ?: return@withWriteTransaction null
        val current = entry(mediaId) ?: return@withWriteTransaction null
        val edits = dao.pending(mediaId)
        val searched =
            database.libraryDao().searchRow(mediaId)
                ?: LibraryMediaEntity(mediaId, synonyms = emptyList(), searchText = "")
        val rows =
            LibraryEntryRows(
                current.entry,
                searched,
                database.libraryDao().genres(mediaId).toSet(),
                current.customLists,
            )
        dao.deletePending(mediaId)
        val hasId = current.entry.entryId != null
        if (hasId || mediaId in unanswered.value) {
            val isKnown = hasId && edits.none { it.isOfAnAdd }
            val base = if (isKnown) DeletedEntry.of(current.withoutEdits(edits)).toJson() else null
            dao.upsertPending(
                listOf(PendingEditEntity(mediaId, PendingField.DELETED, base, value = "true", clock.now())),
            )
        }
        library.delete(listOf(mediaId))
        RemovedRows(viewerId, rows, edits)
    }

    /**
     * Deletes the entry of the media [mediaId] if it is there because of an add. AniList may not have it yet, and then the
     * flush finds out whether it had one before.
     */
    suspend fun undoAdd(mediaId: Int) {
        database.withWriteTransaction {
            val entryId = entry(mediaId)?.entry?.entryId
            if (entryId == null || entryId in fromAdds.value) delete(mediaId)
        }
    }

    /**
     * Puts back what [delete] gave, in place of the deletion. It does nothing once the entry is there again, or the Library
     * is another Viewer's.
     */
    suspend fun restore(removed: RemovedRows) = database.withWriteTransaction {
        val mediaId = removed.rows.entry.mediaId
        if (database.viewerDao().id() != removed.viewerId || entry(mediaId) != null) return@withWriteTransaction
        dao.deletePending(mediaId)
        library.upsert(listOf(removed.rows))
        dao.upsertPending(removed.edits)
    }

    /** The entry of the media [mediaId] as it is on this device, or null when it isn't in the Library. */
    private suspend fun entry(mediaId: Int): EditableEntry? =
        dao.entry(mediaId)?.let { EditableEntry(it.entry, dao.customLists(mediaId).toSet()) }
}

/**
 * Whether the [edit] of a new entry only says what every new one has. Such a field isn't the Viewer's choice, and another
 * device may have added the entry too, with more in it.
 */
private fun EditableEntry.leavesOut(edit: PendingEditEntity): Boolean = edit.value == newEntrysValue(edit.field)

/** What every new entry has in this [field], as JSON, or null for the status: that is always somebody's choice. */
internal fun newEntrysValue(field: PendingField): String? = if (field == PendingField.STATUS) null else NewEntry[field]

private val NewEntry: Map<PendingField, String> = newEntry(mediaId = 0, MediaListStatus.PLANNING).let { new ->
    EntryFields.associate { it.key to it.read(new) }
}

/** An entry of the media [mediaId] with nothing but its [status]. */
internal fun newEntry(mediaId: Int, status: MediaListStatus) = EditableEntry(
    entry = LibraryEntryEntity(
        mediaId = mediaId,
        entryId = null,
        status = status,
        scoreRaw = 0,
        progress = 0,
        progressVolumes = 0,
        rewatches = 0,
        priority = 0,
        private = false,
        notes = null,
        hiddenFromStatusLists = false,
        advancedScores = emptyMap(),
        startedYear = null,
        startedMonth = null,
        startedDay = null,
        completedYear = null,
        completedMonth = null,
        completedDay = null,
        createdAt = null,
        updatedAt = null,
    ),
    customLists = emptySet(),
)

/** This entry with what only AniList gives one, from [aniLists], or without it when AniList has none. */
private fun EditableEntry.identifiedAs(aniLists: DeletedEntry?, now: Instant) = copy(
    entry = entry.copy(
        entryId = aniLists?.entryId,
        priority = aniLists?.priority ?: 0,
        createdAt = if (aniLists == null) now else aniLists.createdAt,
        updatedAt = aniLists?.updatedAt,
    ),
)

/** The card has no synonyms: they come with AniList's answer. */
private fun EditableEntry.toRows(media: MediaCard) = LibraryEntryRows(
    entry = entry,
    media = LibraryMediaEntity(entry.mediaId, synonyms = emptyList(), searchText = media.searchText(emptyList())),
    genres = media.genres.toSet(),
    customLists = customLists,
)
