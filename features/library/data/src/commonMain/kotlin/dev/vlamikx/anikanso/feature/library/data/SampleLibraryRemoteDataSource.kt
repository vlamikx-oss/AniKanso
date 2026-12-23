// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleLibraryEntry
import dev.vlamikx.anikanso.feature.library.data.LibraryRemoteDataSource.Companion.PER_PAGE
import dev.zacsweers.metro.Inject
import kotlinx.datetime.number

/** Answers with the sample Viewer's Library, at once and always: in one chunk for each type, or in pages (ADR-0070). */
@Inject
internal class SampleLibraryRemoteDataSource(private val sample: SampleData) : LibraryRemoteDataSource {

    private val cards = sample.media.associate { it.card.id to it.card }

    override suspend fun chunk(viewerId: Int, type: MediaType, chunk: Int, lane: Lane): Result<LibraryChunk> =
        Result.success(LibraryChunk(entries().filter { it.media.type == type }, hasNext = false))

    override suspend fun entriesOf(viewerId: Int, mediaIds: List<Int>, lane: Lane): Result<FoundEntries> {
        val found = entries().filter { it.media.id in mediaIds }
        return Result.success(FoundEntries(found, found.map { it.media.id }.toSet()))
    }

    /** The sample keeps its Library in this order. */
    override suspend fun page(viewerId: Int, page: Int, lane: Lane): Result<LibraryPage> {
        val rest = entries().drop((page - 1) * PER_PAGE)
        return Result.success(LibraryPage(rest.take(PER_PAGE), hasNext = rest.size > PER_PAGE))
    }

    private fun entries(): List<RemoteLibraryEntry> = sample.library.map { it.toLibraryEntry() }

    private fun SampleLibraryEntry.toLibraryEntry() = RemoteLibraryEntry(
        entry = LibraryEntryEntity(
            mediaId = mediaId,
            entryId = id,
            status = status,
            scoreRaw = scoreRaw,
            progress = progress,
            progressVolumes = 0,
            rewatches = rewatches,
            priority = 0,
            private = false,
            notes = null,
            hiddenFromStatusLists = false,
            advancedScores = emptyMap(),
            startedYear = startedOn?.year,
            startedMonth = startedOn?.month?.number,
            startedDay = startedOn?.day,
            completedYear = completedOn?.year,
            completedMonth = completedOn?.month?.number,
            completedDay = completedOn?.day,
            createdAt = createdAt,
            updatedAt = updatedAt,
        ),
        media = cards.getValue(mediaId),
        synonyms = emptyList(),
        customLists = customLists,
    )
}
