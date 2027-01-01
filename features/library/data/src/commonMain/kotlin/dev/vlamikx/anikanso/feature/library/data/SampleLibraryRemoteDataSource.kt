// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleLibraryEntry
import dev.vlamikx.anikanso.feature.library.data.LibraryRemoteDataSource.Companion.PER_PAGE
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.datetime.number
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Answers with the sample Viewer's Library, at once and always: in one chunk for each type, or in pages. It accepts every
 * edit, and has it until the app ends (ADR-0070).
 */
@SingleIn(AppScope::class)
@Inject
internal class SampleLibraryRemoteDataSource(private val sample: SampleData, private val clock: Clock) :
    LibraryRemoteDataSource {

    private val cards = sample.media.associate { it.card.id to it.card }

    /** The last changed first. */
    private val library = MutableStateFlow(sample.library.map { it.toLibraryEntry() })

    override suspend fun chunk(viewerId: Int, type: MediaType, chunk: Int, lane: Lane): Result<LibraryChunk> =
        Result.success(LibraryChunk(entries().filter { it.media.type == type }, hasNext = false))

    override suspend fun entriesOf(viewerId: Int, mediaIds: List<Int>, lane: Lane): Result<FoundEntries> {
        val found = entries().filter { it.media.id in mediaIds }
        return Result.success(FoundEntries(found, found.map { it.media.id }.toSet()))
    }

    override suspend fun page(viewerId: Int, page: Int, lane: Lane): Result<LibraryPage> {
        val rest = entries().drop((page - 1) * PER_PAGE)
        return Result.success(LibraryPage(rest.take(PER_PAGE), hasNext = rest.size > PER_PAGE))
    }

    override suspend fun media(mediaId: Int, lane: Lane): Result<MediaCard> =
        cards[mediaId]?.let { Result.success(it) } ?: Result.failure(AppError.NotFound())

    override suspend fun airing(
        mediaIds: List<Int>,
        from: Instant,
        until: Instant,
        page: Int,
        lane: Lane,
    ): Result<AiringPage> {
        val rest = sample.airingSchedule
            .filter { it.mediaId in mediaIds && it.episode.airingAt >= from && it.episode.airingAt < until }
            .map { AiringScheduleEntity(it.mediaId, it.episode.episode, it.episode.airingAt) }
            .drop((page - 1) * PER_PAGE)
        return Result.success(AiringPage(rest.take(PER_PAGE), hasNext = rest.size > PER_PAGE))
    }

    override suspend fun save(edit: EntrySave, lane: Lane): Result<RemoteLibraryEntry> {
        val mediaId = edit.entry.entry.mediaId
        val after = library.updateAndGet { entries ->
            val current = entries.firstOrNull { it.entry.mediaId == mediaId } ?: added(mediaId, entries)
            listOf(current.with(edit)) + entries.filter { it.entry.mediaId != mediaId }
        }
        return Result.success(after.first())
    }

    override suspend fun delete(entryId: Int, lane: Lane): Result<Unit> {
        library.update { entries -> entries.filter { it.entry.entryId != entryId } }
        return Result.success(Unit)
    }

    private fun entries(): List<RemoteLibraryEntry> = library.value

    /** An entry as a save begins one that isn't in the Library yet. */
    private fun added(mediaId: Int, entries: List<RemoteLibraryEntry>) = RemoteLibraryEntry(
        entry = newEntry(mediaId, MediaListStatus.PLANNING).entry
            .copy(entryId = entries.maxOf { it.entry.entryId ?: 0 } + 1, createdAt = clock.now()),
        media = cards.getValue(mediaId),
        synonyms = emptyList(),
        customLists = emptySet(),
    )

    /** This entry after the [edit]. AniList too counts a finished Rewatch itself. */
    private fun RemoteLibraryEntry.with(edit: EntrySave): RemoteLibraryEntry {
        val before = EditableEntry(entry, customLists)
        val saved = EntryFields.filter { it.key in edit.fields }
            .fold(before) { saved, field -> field.write(saved, field.read(edit.entry)) }
        val finishedRewatch = saved.finishesRewatchFrom(entry.status) && PendingField.REWATCHES !in edit.fields
        return copy(
            entry = saved.entry.copy(
                rewatches = saved.entry.rewatches + if (finishedRewatch) 1 else 0,
                updatedAt = clock.now(),
            ),
            customLists = saved.customLists,
        )
    }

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
