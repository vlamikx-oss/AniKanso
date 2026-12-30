// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.feature.library.domain.EntryRules
import dev.vlamikx.anikanso.feature.library.domain.EntryScore
import dev.vlamikx.anikanso.feature.library.domain.PartialDate
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import dev.vlamikx.anikanso.feature.library.domain.sectionScores
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import kotlin.time.Clock

/** Applies the Library's rules to the stored entry, one change after another, however fast they come. */
@Inject
internal class RuledEdits(
    private val database: AppDatabase,
    private val pendingEdits: PendingEditStore,
    clock: Clock,
    timeZone: TimeZoneProvider,
) {

    val rules = EntryRules(clock, timeZone)

    /**
     * Changes the entry of the media [mediaId] to what [rule] makes of it, and gives it as it is then. Null when [rule]
     * gives null, or when there is no entry. Logging out deletes the Library, so without a Viewer there is none.
     */
    suspend fun edit(mediaId: Int, rule: (TrackedEntry, MediaCard) -> TrackedEntry?): LibraryEntryEntity? =
        database.withWriteTransaction {
            val stored = database.libraryEditWriteDao().entry(mediaId) ?: return@withWriteTransaction null
            val after = rule(stored.entry.toTracked(), stored.media.toCard()) ?: return@withWriteTransaction null
            stored.entry.with(after).also { save(it) }
        }

    /** Changes the score of the media [mediaId]'s entry, if there is one, to what [rule] makes of it. */
    suspend fun editScore(mediaId: Int, rule: (EntryScore) -> EntryScore) = database.withWriteTransaction {
        val entry = database.libraryEditWriteDao().entry(mediaId)?.entry ?: return@withWriteTransaction
        val viewer = database.viewerDao().viewer().first() ?: return@withWriteTransaction
        val before = entry.toScore(viewer)
        val after = rule(before)
        if (after == before) return@withWriteTransaction
        // Reading the sections can already cap them, and that alone is no edit.
        val sections = after.sections.takeIf { it != before.sections }?.associate { it.name to it.value }
        save(entry.copy(scoreRaw = after.raw, advancedScores = sections ?: entry.advancedScores))
    }

    /** Replaces the notes of the media [mediaId]'s entry, if there is one, without the space around them. */
    suspend fun editNotes(mediaId: Int, notes: String) = database.withWriteTransaction {
        val entry = database.libraryEditWriteDao().entry(mediaId)?.entry ?: return@withWriteTransaction
        val trimmed = notes.trim()
        if (trimmed != entry.notes.orEmpty().trim()) save(entry.copy(notes = trimmed.ifEmpty { null }))
    }

    private suspend fun save(entry: LibraryEntryEntity) {
        val lists = database.libraryEditWriteDao().customLists(entry.mediaId).toSet()
        pendingEdits.save(EditableEntry(entry, lists))
    }
}

internal fun LibraryEntryEntity.toTracked() = TrackedEntry(
    status = status,
    progress = progress,
    progressVolumes = progressVolumes,
    rewatches = rewatches,
    startedOn = partialDate(startedYear, startedMonth, startedDay),
    completedOn = partialDate(completedYear, completedMonth, completedDay),
)

internal fun LibraryEntryEntity.with(tracked: TrackedEntry) = copy(
    status = tracked.status,
    progress = tracked.progress,
    progressVolumes = tracked.progressVolumes,
    rewatches = tracked.rewatches,
    startedYear = tracked.startedOn?.year,
    startedMonth = tracked.startedOn?.month,
    startedDay = tracked.startedOn?.day,
    completedYear = tracked.completedOn?.year,
    completedMonth = tracked.completedOn?.month,
    completedDay = tracked.completedOn?.day,
)

/** The score as the [viewer] gives it: in their Score format, with sections if they score by those. */
internal fun LibraryEntryEntity.toScore(viewer: ViewerEntity) = EntryScore(
    raw = scoreRaw,
    format = viewer.scoreFormat,
    sections = if (viewer.advancedScoringEnabled) {
        sectionScores(advancedScores, viewer.advancedScoringSections, viewer.scoreFormat)
    } else {
        emptyList()
    },
)

/** A date with any part known is set. */
private fun partialDate(year: Int?, month: Int?, day: Int?): PartialDate? =
    if (year == null && month == null && day == null) null else PartialDate(year, month, day)
