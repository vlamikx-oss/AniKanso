// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.AppError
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
        // Until the check below is done too, a full fetch stays as due as it was.
        store(viewerId, listed, LibrarySyncEntity(newestChange(listed), last?.lastFullFetchAt ?: startedAt))
            .onFailure { return Result.failure(it) }

        val unlisted = database.libraryWriteDao().mediaIds() - listed.map { it.entry.mediaId }.toSet()
        val answers = unlisted.chunked(MAX_ENTRIES_OF).map { mediaIds ->
            remote.entriesOf(viewerId, mediaIds, lane).getOrElse { return Result.failure(it) }
        }
        val found = answers.flatMap { it.entries }.onePerMedia()
        val gone = unlisted - answers.flatMap { it.mediaIds }.toSet()
        return store(viewerId, found, LibrarySyncEntity(newestChange(listed + found), startedAt), gone)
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
        return Result.success(entries.onePerMedia())
    }

    /**
     * Writes the [entries] and removes the [gone] ones, in one transaction with [sync]. It writes nothing once the
     * Viewer's data was wiped, or is someone else's: they logged out while AniList was answering.
     */
    private suspend fun store(
        viewerId: Int,
        entries: List<RemoteLibraryEntry>,
        sync: LibrarySyncEntity,
        gone: List<Int> = emptyList(),
    ): Result<Unit> {
        val rows = entries.map { it.toRows() }
        val stored = database.withWriteTransaction {
            val isTheirs = database.viewerDao().id() == viewerId
            if (isTheirs) {
                database.catalogueDao().upsert(media = entries.map { it.media })
                database.libraryWriteDao().upsert(rows)
                database.libraryWriteDao().delete(gone)
                database.libraryWriteDao().setSync(sync)
            }
            isTheirs
        }
        return if (stored) Result.success(Unit) else Result.failure(AppError.Unknown())
    }
}

/**
 * Each entry once, although AniList gives it once for each list it is in. A media that was removed and added again
 * between two chunks has two entries, and the newer one, with the higher id, is the one that is left.
 */
private fun List<RemoteLibraryEntry>.onePerMedia(): List<RemoteLibraryEntry> =
    groupBy { it.entry.mediaId }.values.map { same -> same.maxBy { it.entry.entryId } }

private fun newestChange(entries: List<RemoteLibraryEntry>): Instant? =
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
