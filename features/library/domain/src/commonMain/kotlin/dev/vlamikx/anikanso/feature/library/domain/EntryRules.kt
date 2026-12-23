// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.progressLimit
import dev.vlamikx.anikanso.core.model.progressTotal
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
)

/** A day of which any part may be unknown. */
data class PartialDate(val year: Int?, val month: Int?, val day: Int?)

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

    private fun TrackedEntry.underWay(): TrackedEntry = when (status) {
        MediaListStatus.CURRENT, MediaListStatus.REPEATING -> this

        // Only from here does it start: a paused one was started before, even if nobody knows when.
        MediaListStatus.PLANNING -> copy(status = MediaListStatus.CURRENT, startedOn = startedOn ?: today())

        MediaListStatus.PAUSED, MediaListStatus.DROPPED, MediaListStatus.COMPLETED ->
            copy(status = MediaListStatus.CURRENT)
    }

    private fun TrackedEntry.completed(media: MediaCard) = copy(
        status = MediaListStatus.COMPLETED,
        progress = media.progressTotal ?: progress,
        progressVolumes = media.volumes ?: progressVolumes,
        rewatches = if (status == MediaListStatus.REPEATING) rewatches + 1 else rewatches,
        completedOn = completedOn ?: today(),
    )

    private fun today(): PartialDate = clock.todayIn(timeZone()).let { PartialDate(it.year, it.month.number, it.day) }
}
