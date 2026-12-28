// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.progressLimit
import dev.vlamikx.anikanso.core.model.progressTotal
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** What the [EntryRules] read and change of a Library entry. */
data class TrackedEntry(
    val status: MediaListStatus,
    /** The episodes watched or the chapters read. */
    val progress: Int,
    val progressVolumes: Int,
    val rewatches: Int,
    val startedOn: PartialDate?,
    val completedOn: PartialDate?,
) {
    companion object {
        /** What a title that isn't in the Library starts from. It is as good as planned: nothing of it is done. */
        val New = TrackedEntry(MediaListStatus.PLANNING, 0, 0, 0, startedOn = null, completedOn = null)
    }
}

/**
 * A status that the Viewer picked: the entry [before] it, and [after] it with all that the status filled in. The next pick
 * takes it back.
 */
data class StatusPick(val before: TrackedEntry, val after: TrackedEntry)

/** A day of which any part may be unknown. */
data class PartialDate(val year: Int?, val month: Int?, val day: Int?)

/** All of the day is known. */
fun LocalDate.toPartialDate(): PartialDate = PartialDate(year, month.number, day)

/** What else changes when the Viewer changes a Library entry, as AniList would do it. Today is by [clock] and [timeZone]. */
class EntryRules(private val clock: Clock, private val timeZone: TimeZoneProvider) {

    /**
     * The [entry] of [media] with one more episode or chapter, or null when nothing more of it is out. A finished
     * Rewatch counts, and an entry in Planning starts. [airedEpisodes] is how many episodes of an airing anime have
     * aired so far.
     */
    fun plusOne(entry: TrackedEntry, media: MediaCard, airedEpisodes: Int?): TrackedEntry? {
        val limit = media.progressLimit(airedEpisodes)
        if (entry.status == MediaListStatus.COMPLETED || (limit != null && entry.progress >= limit)) return null

        val further = entry.underWay().copy(progress = entry.progress + 1)
        val total = media.progressTotal
        return if (total != null && further.progress >= total) further.completed(media) else further
    }

    /**
     * The [entry] of [media] with this [status]. Completing it fills in the totals and the day, a Rewatch begins at 0, and
     * watching starts an entry that was only planned. For one that is new to the Library, [entry] is [TrackedEntry.New].
     *
     * It takes the place of the [last] pick, whose changes go, except of a field that has been changed again since then.
     */
    fun pick(entry: TrackedEntry, media: MediaCard, status: MediaListStatus, last: StatusPick? = null): StatusPick {
        val before = last?.takenBackFrom(entry) ?: entry
        val after = when (status) {
            before.status -> before
            MediaListStatus.CURRENT -> before.underWay().copy(status = status)
            MediaListStatus.REPEATING -> before.copy(status = status, progress = 0, progressVolumes = 0)
            MediaListStatus.COMPLETED -> before.completed(media)
            MediaListStatus.PLANNING, MediaListStatus.PAUSED, MediaListStatus.DROPPED -> before.copy(status = status)
        }
        return StatusPick(before, after)
    }

    /**
     * The [entry] of [media] after this [change], with what comes with it. Progress and volumes stay between 0 and the
     * known total, however many are out. More of either starts an entry in Planning, and progress up to the total
     * completes one. A lower number is a correction, which leaves the status.
     */
    fun change(entry: TrackedEntry, media: MediaCard, change: EntryChange): TrackedEntry = when (change) {
        is EntryChange.Progress -> {
            val count = change.count.within(media.progressTotal)
            val isMore = count > entry.progress
            val changed = entry.startedIf(isMore).copy(progress = count)
            val completes = isMore && count == media.progressTotal && entry.status != MediaListStatus.COMPLETED
            if (completes) changed.completed(media) else changed
        }

        is EntryChange.Volumes -> {
            val count = change.count.within(media.volumes)
            entry.startedIf(count > entry.progressVolumes).copy(progressVolumes = count)
        }

        is EntryChange.Rewatches -> entry.copy(rewatches = change.count.within(MAX_REWATCHES))

        is EntryChange.Started -> entry.copy(startedOn = change.on)

        is EntryChange.Completed -> entry.copy(completedOn = change.on)
    }

    private fun Int.within(total: Int?): Int = coerceIn(0, total ?: Int.MAX_VALUE)

    /** Only what was planned gets under way. A paused or dropped entry stays that until its status is picked. */
    private fun TrackedEntry.startedIf(isMore: Boolean): TrackedEntry =
        if (isMore && status == MediaListStatus.PLANNING) underWay() else this

    private fun StatusPick.takenBackFrom(entry: TrackedEntry): TrackedEntry {
        fun <T> untouched(field: TrackedEntry.() -> T): T =
            if (entry.field() == after.field()) before.field() else entry.field()
        return TrackedEntry(
            status = untouched { status },
            progress = untouched { progress },
            progressVolumes = untouched { progressVolumes },
            rewatches = untouched { rewatches },
            startedOn = untouched { startedOn },
            completedOn = untouched { completedOn },
        )
    }

    private fun TrackedEntry.underWay(): TrackedEntry = when (status) {
        MediaListStatus.CURRENT, MediaListStatus.REPEATING -> this

        // Only from here does it start: a paused one was started before, even if nobody knows when.
        MediaListStatus.PLANNING -> copy(status = MediaListStatus.CURRENT, startedOn = startedOn ?: todayAsDate())

        MediaListStatus.PAUSED, MediaListStatus.DROPPED, MediaListStatus.COMPLETED ->
            copy(status = MediaListStatus.CURRENT)
    }

    private fun TrackedEntry.completed(media: MediaCard) = copy(
        status = MediaListStatus.COMPLETED,
        progress = media.progressTotal ?: progress,
        progressVolumes = media.volumes ?: progressVolumes,
        rewatches = if (status == MediaListStatus.REPEATING) rewatches + 1 else rewatches,
        completedOn = completedOn ?: todayAsDate(),
    )

    /** The day it is for the user. */
    fun today(): LocalDate = clock.todayIn(timeZone())

    private fun todayAsDate(): PartialDate = today().toPartialDate()
}
