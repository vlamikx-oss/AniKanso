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
import dev.zacsweers.metro.Inject
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Makes the Viewer's edits: each goes to the entry's own tables, and what AniList doesn't have yet to its Pending edit,
 * in one transaction (ADR-0066). An entry has one Pending edit, which every further edit merges into.
 */
@Inject
internal class PendingEditStore(private val database: AppDatabase, private val clock: Clock) {

    private val library = database.libraryWriteDao()
    private val entries = database.libraryEntryWriteDao()
    private val pending = database.pendingEditWriteDao()

    /**
     * Stores [edited] in place of the entry of the same media, which has to be there. A field that is back at what
     * AniList has isn't pending any more.
     */
    suspend fun save(edited: EditableEntry) = database.withWriteTransaction {
        val mediaId = edited.entry.mediaId
        val current = checkNotNull(entry(mediaId)) { "The media $mediaId isn't in the Library." }
        val waiting = pending.of(mediaId)
        val bases = waiting.associate { it.field to it.base }
        val aniLists = current.withoutEdits(waiting)
        // AniList counts it too, if it knows of the Rewatch. Sending the count as well would count it twice, or look
        // like a Conflict.
        val aniListCounts = current.entry.entryId != null &&
            edited.finishesRewatchFrom(current.entry.status) &&
            edited.finishesRewatchFrom(aniLists.entry.status)
        val now = clock.now()
        val edits = EntryFields
            .filter { it.read(edited) != it.read(current) }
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
        pending.delete(mediaId, undone.map { it.field })
        pending.upsert(changed)
        entries.update(edited.entry, edited.customLists)
    }

    /**
     * Adds an entry of [media], and gives whether it did: one that is there stays as it is. Adding back an entry whose
     * deletion AniList doesn't know of edits the one it still has.
     */
    suspend fun add(added: EditableEntry, media: MediaCard): Boolean = database.withWriteTransaction {
        val mediaId = added.entry.mediaId
        if (entry(mediaId) != null) return@withWriteTransaction false

        val aniLists = pending.of(mediaId).firstOrNull { it.field == PendingField.DELETED }
            ?.base?.let(DeletedEntry::fromJson)
        val now = clock.now()
        val edits = EntryFields.map { field ->
            PendingEditEntity(mediaId, field.key, aniLists?.fields?.get(field.key), field.read(added), now)
        }
        pending.deleteAll(mediaId)
        pending.upsert(
            if (aniLists == null) edits.filterNot(added::leavesOut) else edits.filter { it.value != it.base },
        )
        library.upsert(listOf(added.identifiedAs(aniLists, now).toRows(media)))
        true
    }

    /** Deletes the entry of the media [mediaId]. One that AniList never had leaves nothing to send. */
    suspend fun delete(mediaId: Int) = database.withWriteTransaction {
        val current = entry(mediaId) ?: return@withWriteTransaction
        val edits = pending.of(mediaId)
        pending.deleteAll(mediaId)
        if (current.entry.entryId != null) {
            val base = DeletedEntry.of(current.withoutEdits(edits)).toJson()
            pending.upsert(
                listOf(PendingEditEntity(mediaId, PendingField.DELETED, base, value = "true", clock.now())),
            )
        }
        library.delete(listOf(mediaId))
    }

    /** The entry of the media [mediaId] as it is on this device, or null when it isn't in the Library. */
    private suspend fun entry(mediaId: Int): EditableEntry? =
        entries.entry(mediaId)?.let { EditableEntry(it.entry, entries.customLists(mediaId).toSet()) }
}

/**
 * Whether the [edit] of a new entry only says what every new one has. Such a field isn't the Viewer's choice, and another
 * device may have added the entry too, with more in it.
 */
private fun EditableEntry.leavesOut(edit: PendingEditEntity): Boolean =
    edit.field != PendingField.STATUS && edit.value == NewEntry.getValue(edit.field)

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
