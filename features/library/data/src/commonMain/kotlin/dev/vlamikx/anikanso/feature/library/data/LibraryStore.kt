// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryRows
import dev.vlamikx.anikanso.core.database.LibraryMediaEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.PendingEditEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Instant

/**
 * Writes what AniList gave of the Viewer's Library to all the tables it goes to, under the Pending edits: what waits to
 * be sent stays as the Viewer left it (ADR-0066).
 */
@SingleIn(AppScope::class)
@Inject
internal class LibraryStore(private val database: AppDatabase, private val removals: UndoableRemovals) {

    /** The media whose edits AniList has answered since the app started, each with the [answerCount] its last made. */
    private val lastAnswers = MutableStateFlow(emptyMap<Int, Int>())

    /** How many edits AniList has answered. A Sync notes it before it asks, and gives it to [write] with the answer. */
    val answerCount: Int get() = lastAnswers.value.values.maxOrNull() ?: 0

    /**
     * Notes that AniList has just answered an edit of the media [mediaId]. What a Sync asked for before that may be from
     * before the edit, and would undo it here.
     */
    fun answered(mediaId: Int) = lastAnswers.update { it + (mediaId to (it.values.maxOrNull() ?: 0) + 1) }

    /**
     * Writes the [entries] and removes the [gone] ones, in one transaction with [sync], which stays as it was when null.
     * An entry with a Pending edit isn't removed: sending the edit finds out that it is gone. One that was deleted here
     * doesn't come back, but an undo of that brings back what AniList has now.
     *
     * An entry with an edit that AniList answered after the first [answersBefore] stays as that answer left it.
     *
     * It writes nothing once the Viewer's data was wiped, or is someone else's: they logged out while AniList was
     * answering.
     */
    suspend fun write(
        viewerId: Int,
        entries: List<RemoteLibraryEntry>,
        sync: LibrarySyncEntity?,
        gone: List<Int> = emptyList(),
        answersBefore: Int = answerCount,
    ): Result<Unit> {
        val rows = entries.map { it.toRows() }
        val stored = database.withWriteTransaction {
            val isTheirs = database.viewerDao().id() == viewerId
            if (isTheirs) {
                val newer = lastAnswers.value.filterValues { it > answersBefore }.keys
                database.catalogueDao().upsert(media = entries.map { it.media })
                val pending = database.libraryEditWriteDao().pending().groupBy { it.mediaId }
                val current = rows.filter { it.entry.mediaId !in newer }
                database.libraryWriteDao().upsert(
                    current.mapNotNull { it.under(pending[it.entry.mediaId].orEmpty()) },
                )
                current.forEach(removals::found)
                database.libraryWriteDao().delete(gone - pending.keys - newer)
                sync?.let { database.libraryWriteDao().setSync(it) }
            }
            isTheirs
        }
        return if (stored) Result.success(Unit) else Result.failure(AppError.Unknown())
    }
}

/**
 * Each media once, with the newer of its entries, the one with the higher id. AniList can give the same entry twice, and
 * a media that was removed and added again between two requests has two.
 */
internal fun List<RemoteLibraryEntry>.onePerMedia(): List<RemoteLibraryEntry> =
    groupBy { it.entry.mediaId }.values.map { same -> same.maxWith(compareBy { it.entry.entryId }) }

/** When the last changed of the [entries] did, by AniList's clock, or null when it knows that of none. */
internal fun newestChange(entries: List<RemoteLibraryEntry>): Instant? =
    entries.mapNotNull { it.entry.updatedAt }.maxOrNull()

private fun RemoteLibraryEntry.toRows() = LibraryEntryRows(
    entry = entry,
    media = LibraryMediaEntity(entry.mediaId, synonyms, media.searchText(synonyms)),
    genres = media.genres.toSet(),
    customLists = customLists,
)

/** What to store of these rows with the Pending [edits] on top, or null when the Viewer deleted the entry here. */
internal fun LibraryEntryRows.under(edits: List<PendingEditEntity>): LibraryEntryRows? {
    if (edits.any { it.field == PendingField.DELETED }) return null
    val edited = EditableEntry(entry, customLists).withEdits(edits)
    return copy(entry = edited.entry, customLists = edited.customLists)
}

/** The titles and the [synonyms], folded, one per line, so that no match runs from one into the next. */
internal fun MediaCard.searchText(synonyms: List<String>): String =
    (with(title) { listOfNotNull(romaji, english, native) } + synonyms).joinToString("\n", transform = ::fold)
