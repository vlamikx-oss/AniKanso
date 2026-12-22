// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaListStatus.COMPLETED
import dev.vlamikx.anikanso.core.model.MediaListStatus.CURRENT
import dev.vlamikx.anikanso.core.model.MediaListStatus.DROPPED
import dev.vlamikx.anikanso.core.model.MediaListStatus.PAUSED
import dev.vlamikx.anikanso.core.model.MediaListStatus.PLANNING
import dev.vlamikx.anikanso.core.model.MediaListStatus.REPEATING
import dev.vlamikx.anikanso.core.model.MediaType
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** The Viewer's anime Custom lists. */
internal val SampleCustomLists = listOf("Rainy evenings", "Watch with Mum")

/**
 * The Library of the sample Viewer, last change first. The titles in no run, the last ones of each list, aren't in it.
 */
internal fun sampleLibrary(catalogue: SampleCatalogue, calendar: SampleCalendar): List<SampleLibraryEntry> {
    val media = catalogue.airingAnime.inRuns(CURRENT to 4, PLANNING to 1, CURRENT to 11, PAUSED to 1) +
        catalogue.manga.inRuns(
            CURRENT to 10,
            COMPLETED to 2,
            PLANNING to 3,
            REPEATING to 1,
            PAUSED to 1,
            DROPPED to 1,
        ) +
        catalogue.finishedAnime.inRuns(
            CURRENT to 48,
            REPEATING to 2,
            COMPLETED to 9,
            PAUSED to 3,
            DROPPED to 2,
        ) +
        catalogue.upcomingAnime.inRuns(PLANNING to 5)
    return media.mapIndexed { index, (sampleMedia, status) -> entry(index, sampleMedia, status, calendar) }
        .sortedByDescending { it.updatedAt }
}

/** Gives the first media of the list the first status, for as many as its run is long, then the next. */
private fun List<SampleMedia>.inRuns(
    vararg runs: Pair<MediaListStatus, Int>,
): List<Pair<SampleMedia, MediaListStatus>> = zip(runs.flatMap { (status, length) -> List(length) { status } })

private fun entry(
    index: Int,
    media: SampleMedia,
    status: MediaListStatus,
    calendar: SampleCalendar,
): SampleLibraryEntry {
    val started = status != PLANNING
    val progress = progress(index, media, status)
    // An airing anime can't be begun before its premiere, nor an episode watched before it aired.
    val premiere = media.airingOf(episode = 1)?.takeIf { started }
    val watched = media.airingOf(episode = progress)?.takeIf { started }
    val changed = calendar.now - LAST_CHANGE - BETWEEN_CHANGES * index
    val updatedAt = maxOf(changed, watched?.plus(1.hours) ?: changed)
    val added = changed - 30.days - 1.days * spread(index, step = 37, size = 300)
    val createdAt = maxOf(added, premiere ?: added)
    return SampleLibraryEntry(
        id = SampleData.FIRST_ID + index,
        mediaId = media.card.id,
        status = status,
        progress = progress,
        // Every fourth is unscored, and so is all that hasn't begun.
        scoreRaw = if (!started || index % UNSCORED_EVERY == 0) 0 else score(index),
        rewatches = if (status == REPEATING) 1 else 0,
        customLists = customLists(index, media),
        startedOn = if (started) calendar.dateOf(createdAt) else null,
        completedOn = when (status) {
            COMPLETED -> calendar.dateOf(updatedAt)

            // The day of the first time through.
            REPEATING -> calendar.dateOf(createdAt + 20.days)

            else -> null
        },
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

/** When this airing anime had or has its [episode], one a week. Null for any other media. */
private fun SampleMedia.airingOf(episode: Int): Instant? =
    card.nextAiringEpisode?.let { it.airingAt - 7.days * (it.episode - episode) }

/** From 45 to 100, in steps of 5. */
private fun score(index: Int) = LOWEST_SCORE + SCORE_STEP * spread(index, step = 7, size = 12)

/** Short of the end, except when completed. An airing anime is up to three episodes behind, or Caught up. */
private fun progress(index: Int, media: SampleMedia, status: MediaListStatus): Int {
    val card = media.card
    val length = card.episodes ?: card.chapters
    val aired = card.nextAiringEpisode?.let { it.episode - 1 }
    return when {
        status == PLANNING -> 0
        status == COMPLETED -> checkNotNull(length) { "${card.title.romaji} is completed but has no end." }
        aired != null -> (aired - (index + 1) % BEHIND_STEPS).coerceAtLeast(1)
        length != null -> spread(index, step = 5, size = length)
        else -> 1 + spread(index, step = 13, size = 90)
    }
}

/** Some anime are in one list, and a few in both. */
private fun customLists(index: Int, media: SampleMedia): Set<String> = when {
    media.card.type != MediaType.ANIME -> emptySet()

    else -> buildSet {
        if (index % FIRST_LIST_EVERY == 0) add(SampleCustomLists.first())
        if (index % SECOND_LIST_EVERY == 0) add(SampleCustomLists.last())
    }
}

private const val LOWEST_SCORE = 45
private const val SCORE_STEP = 5
private const val UNSCORED_EVERY = 4
private const val BEHIND_STEPS = 4
private const val FIRST_LIST_EVERY = 5
private const val SECOND_LIST_EVERY = 7

private val LAST_CHANGE = 25.minutes
private val BETWEEN_CHANGES = 7.hours
