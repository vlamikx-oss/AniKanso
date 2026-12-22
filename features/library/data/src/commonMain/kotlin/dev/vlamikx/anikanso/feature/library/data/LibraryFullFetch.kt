// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryRows
import dev.vlamikx.anikanso.core.database.LibraryMediaEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.data.LibraryRemoteDataSource.Companion.MAX_ENTRIES_OF
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Fetches the Viewer's whole Library, anime and manga, and makes the stored one match it. Nothing else removes the
 * entries that AniList no longer has (ADR-0072).
 */
@Inject
internal class LibraryFullFetch(
    private val remote: LibraryRemoteDataSource,
    private val database: AppDatabase,
    private val clock: Clock,
) {

    /**
     * Stores every entry AniList lists as soon as all are here, then looks for the stored ones it didn't list. AniList
     * leaves out an entry that is hidden from status lists and in no Custom list, so only a second question tells such
     * an entry from a deleted one.
     */
    suspend fun run(viewerId: Int, lane: Lane): Result<Unit> {
        val startedAt = clock.now()
        val listed = listedEntries(viewerId, lane).getOrElse { return Result.failure(it) }
        val last = database.libraryDao().sync().first()
        // Until the check below is done too, the next Sync has to come back for it.
        store(listed, lastFullFetchAt = last?.lastFullFetchAt ?: startedAt)

        val unlisted = database.libraryWriteDao().mediaIds() - listed.map { it.entry.mediaId }.toSet()
        val found = unlisted.chunked(MAX_ENTRIES_OF).map { mediaIds ->
            remote.entriesOf(viewerId, mediaIds, lane).getOrElse { return Result.failure(it) }
        }
        val gone = unlisted - found.flatMap { it.mediaIds }.toSet()
        store(found.flatMap { it.entries }, lastFullFetchAt = startedAt, listed = listed, gone = gone)
        return Result.success(Unit)
    }

    /** Every entry AniList lists, once each. */
    private suspend fun listedEntries(viewerId: Int, lane: Lane): Result<List<RemoteLibraryEntry>> {
        val entries = MediaType.entries.flatMap { type ->
            buildList {
                var number = 1
                do {
                    val chunk = remote.chunk(viewerId, type, number++, lane).getOrElse { return Result.failure(it) }
                    addAll(chunk.entries)
                } while (chunk.hasNext)
            }
        }
        return Result.success(entries.distinctBy { it.entry.entryId })
    }

    /** Writes the [entries] and removes the [gone] ones, in one transaction with how far the Library now is. */
    private suspend fun store(
        entries: List<RemoteLibraryEntry>,
        lastFullFetchAt: Instant,
        listed: List<RemoteLibraryEntry> = emptyList(),
        gone: List<Int> = emptyList(),
    ) {
        val rows = entries.map { it.toRows() }
        val newestUpdatedAt = (listed + entries).mapNotNull { it.entry.updatedAt }.maxOrNull()
        database.withWriteTransaction {
            database.catalogueDao().upsert(media = entries.map { it.media })
            database.libraryWriteDao().upsert(rows)
            database.libraryWriteDao().delete(gone)
            database.libraryWriteDao().setSync(LibrarySyncEntity(newestUpdatedAt, lastFullFetchAt))
        }
    }
}

private fun RemoteLibraryEntry.toRows() = LibraryEntryRows(
    entry = entry,
    media = LibraryMediaEntity(entry.mediaId, synonyms, searchText()),
    genres = media.genres.toSet(),
    customLists = customLists,
)

/** The titles and the synonyms, folded, one per line, so that no match runs from one into the next. */
private fun RemoteLibraryEntry.searchText(): String =
    (with(media.title) { listOfNotNull(romaji, english, native) } + synonyms).joinToString("\n", transform = ::fold)
