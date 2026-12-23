// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.airedEpisodes
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.domain.EntryRules
import dev.vlamikx.anikanso.feature.library.domain.PartialDate
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.time.Clock

/** Applies the Library's rules to the stored entry, one change after another, however fast they come. */
@ContributesBinding(AppScope::class)
@Inject
internal class LibraryEntryActionsImpl(
    private val database: AppDatabase,
    private val pendingEdits: PendingEditStore,
    clock: Clock,
    timeZone: TimeZoneProvider,
) : LibraryEntryActions {

    private val rules = EntryRules(clock, timeZone)

    /** Logging out deletes the Library, so without a Viewer there is no entry. */
    override suspend fun incrementProgress(mediaId: Int): IncrementResult = database.withWriteTransaction {
        val stored =
            database.libraryEditWriteDao().entry(mediaId) ?: return@withWriteTransaction IncrementResult.Unchanged
        val card = stored.media.toCard()
        val after = rules.plusOne(stored.entry.toTracked(), card, card.airedEpisodes(newestAired = null))
            ?: return@withWriteTransaction IncrementResult.Unchanged
        val lists = database.libraryEditWriteDao().customLists(mediaId).toSet()
        pendingEdits.save(EditableEntry(stored.entry.with(after), lists))

        if (after.status == MediaListStatus.COMPLETED) {
            IncrementResult.Completed(scored = stored.entry.scoreRaw > 0)
        } else {
            IncrementResult.Progressed
        }
    }
}

private fun LibraryEntryEntity.toTracked() = TrackedEntry(
    status = status,
    progress = progress,
    progressVolumes = progressVolumes,
    rewatches = rewatches,
    startedOn = partialDate(startedYear, startedMonth, startedDay),
    completedOn = partialDate(completedYear, completedMonth, completedDay),
)

private fun LibraryEntryEntity.with(tracked: TrackedEntry) = copy(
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

/** A date with any part known is set. */
private fun partialDate(year: Int?, month: Int?, day: Int?): PartialDate? =
    if (year == null && month == null && day == null) null else PartialDate(year, month, day)
