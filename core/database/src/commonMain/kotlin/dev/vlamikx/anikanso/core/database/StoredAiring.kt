// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.airedEpisodes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * What the stored airing schedule says at one moment: the [newestAired] episode and the [next] one of each anime, by its
 * media id. An anime without such an episode is missing.
 */
data class StoredAiring(private val newestAired: Map<Int, Int>, private val next: Map<Int, AiringEpisode>) {

    /**
     * The [card] with the next episode that is stored, if one is. A card has the one that was next when it came, and
     * keeps that only until it has aired.
     */
    fun withNextEpisode(card: MediaCard): MediaCard {
        val ofCard = card.nextAiringEpisode?.takeIf { it.episode > (newestAired[card.id] ?: 0) }
        return card.copy(nextAiringEpisode = next[card.id] ?: ofCard)
    }

    /** How many episodes of this airing anime have aired so far, or null when that's unknown or it isn't airing. */
    fun airedEpisodes(card: MediaCard): Int? = withNextEpisode(card).airedEpisodes(newestAired[card.id])
}

/** The stored schedule as of now, and again each time it changes or an episode airs. */
@OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`.
fun AiringScheduleDao.storedAiring(clock: Clock): Flow<StoredAiring> = episodes().transformLatest { episodes ->
    while (true) {
        val now = clock.now()
        emit(episodes.asOf(now))
        val nextAt = episodes.map { it.airingAt }.filter { it > now }.minOrNull() ?: break
        // No longer, because a wait stands still while the computer sleeps.
        delay((nextAt - now).coerceAtMost(LongestWait))
    }
}.distinctUntilChanged()

private fun List<AiringScheduleEntity>.asOf(now: Instant): StoredAiring {
    val (aired, coming) = partition { it.airingAt <= now }
    return StoredAiring(
        newestAired = aired.groupBy { it.mediaId }.mapValues { (_, episodes) -> episodes.maxOf { it.episode } },
        next = coming.groupBy { it.mediaId }.mapValues { (_, episodes) ->
            episodes.minWith(compareBy({ it.airingAt }, { it.episode })).let { AiringEpisode(it.episode, it.airingAt) }
        },
    )
}

private val LongestWait = 1.minutes
