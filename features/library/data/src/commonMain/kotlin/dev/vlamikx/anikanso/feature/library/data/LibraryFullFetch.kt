// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.data.LibraryRemoteDataSource.Companion.PER_PAGE
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Fetches the Viewer's whole Library, anime and manga, and makes the stored one match it. Nothing else removes the
 * entries that AniList no longer has (ADR-0072).
 */
@Inject
internal class LibraryFullFetch(
    private val remote: LibraryRemoteDataSource,
    private val store: LibraryStore,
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
        val answersBefore = store.answerCount
        val listed = listedEntries(viewerId, lane).getOrElse { return Result.failure(it) }
        val last = database.libraryDao().sync().first()
        // Until the check below is done too, a full fetch stays as due as it was, and a delta walk goes as far back.
        val sync = last ?: LibrarySyncEntity(markerOf(listed, startedAt), startedAt)
        store.write(viewerId, listed, sync, answersBefore = answersBefore)
            .onFailure { return Result.failure(it) }

        val unlisted = database.libraryWriteDao().mediaIds() - listed.map { it.entry.mediaId }.toSet()
        val answers = unlisted.chunked(PER_PAGE).map { mediaIds ->
            remote.entriesOf(viewerId, mediaIds, lane).getOrElse { return Result.failure(it) }
        }
        val found = answers.flatMap { it.entries }.onePerMedia()
        val gone = unlisted - answers.flatMap { it.mediaIds }.toSet()
        val finished = LibrarySyncEntity(markerOf(listed + found, startedAt), startedAt)
        return store.write(viewerId, found, finished, gone, answersBefore)
    }

    /**
     * How far back the next delta walk goes. An entry can change after its answer came, and then another one before its
     * own did, so the newest change of the [entries] doesn't tell that every older one is here. Going back by as long
     * as the fetch took since [startedAt] is always enough, and it needs no match between the device's clock and
     * AniList's.
     */
    private fun markerOf(entries: List<RemoteLibraryEntry>, startedAt: Instant): Instant? {
        val took = (clock.now() - startedAt).coerceAtLeast(Duration.ZERO)
        // AniList drops the fraction of a second, so this does too.
        return newestChange(entries)?.let { Instant.fromEpochSeconds((it - took).epochSeconds) }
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
}
