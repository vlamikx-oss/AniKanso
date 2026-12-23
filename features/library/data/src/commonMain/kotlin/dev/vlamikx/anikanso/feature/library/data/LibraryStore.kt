// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryRows
import dev.vlamikx.anikanso.core.database.LibraryMediaEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.zacsweers.metro.Inject
import kotlin.time.Instant

/** Writes what AniList gave of the Viewer's Library to all the tables it goes to. */
@Inject
internal class LibraryStore(private val database: AppDatabase) {

    /**
     * Writes the [entries] and removes the [gone] ones, in one transaction with [sync], which stays as it was when null.
     * It writes nothing once the Viewer's data was wiped, or is someone else's: they logged out while AniList was
     * answering.
     */
    suspend fun write(
        viewerId: Int,
        entries: List<RemoteLibraryEntry>,
        sync: LibrarySyncEntity?,
        gone: List<Int> = emptyList(),
    ): Result<Unit> {
        val rows = entries.map { it.toRows() }
        val stored = database.withWriteTransaction {
            val isTheirs = database.viewerDao().id() == viewerId
            if (isTheirs) {
                database.catalogueDao().upsert(media = entries.map { it.media })
                database.libraryWriteDao().upsert(rows)
                database.libraryWriteDao().delete(gone)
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
    groupBy { it.entry.mediaId }.values.map { same -> same.maxBy { it.entry.entryId } }

/** When the last changed of the [entries] did, by AniList's clock, or null when it knows that of none. */
internal fun newestChange(entries: List<RemoteLibraryEntry>): Instant? =
    entries.mapNotNull { it.entry.updatedAt }.maxOrNull()

private fun RemoteLibraryEntry.toRows() = LibraryEntryRows(
    entry = entry,
    media = LibraryMediaEntity(entry.mediaId, synonyms, searchText()),
    genres = media.genres.toSet(),
    customLists = customLists,
)

/** The titles and the synonyms, folded, one per line, so that no match runs from one into the next. */
private fun RemoteLibraryEntry.searchText(): String =
    (with(media.title) { listOfNotNull(romaji, english, native) } + synonyms).joinToString("\n", transform = ::fold)
