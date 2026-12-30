// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.database.CountedEntry
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.TypeStats

/**
 * These Stats with the statuses, formats and lengths that have a single title, which AniList leaves out although its
 * totals count them. They are looked up in the [library]. The other charts have theirs.
 */
internal fun Stats.withSingleTitles(library: List<CountedEntry>): Stats = copy(
    anime = anime.withSingleTitles(library.filter { it.type == MediaType.ANIME }),
    manga = manga.withSingleTitles(library.filter { it.type == MediaType.MANGA }),
)

private fun TypeStats.withSingleTitles(library: List<CountedEntry>): TypeStats {
    // AniList counts a planned title in the statuses alone, and not in the total.
    val (planned, begun) = library.partition { it.status == MediaListStatus.PLANNING }
    val begunStatuses = statuses.filter { it.key != MediaListStatus.PLANNING }
    val plannedStatus = statuses - begunStatuses.toSet()
    return copy(
        statuses = begunStatuses.withSingleTitles(titles, begun) { it.status } +
            plannedStatus.ifEmpty { listOfNotNull(planned.singleOrNull()?.toGroup(MediaListStatus.PLANNING)) },
        formats = formats.withSingleTitles(titles, begun) { it.format },
        lengths = lengths.withSingleTitles(titles, begun) { entry ->
            (if (entry.type == MediaType.ANIME) entry.episodes else entry.chapters)
                ?.let { lengthBucket(it, entry.type) }
        },
    )
}

/** Adds a group for each key that one of the [entries] has alone, as long as titles of all [titles] are missing. */
private fun <Key : Any> List<StatsGroup<Key>>.withSingleTitles(
    titles: Int,
    entries: List<CountedEntry>,
    keyOf: (CountedEntry) -> Key?,
): List<StatsGroup<Key>> {
    // The Library may be newer than the Stats. The groups never have more titles than the total.
    val missing = titles - sumOf { it.titles }
    if (missing <= 0) return this
    val known = map { it.key }.toSet()
    val single = entries.groupBy(keyOf).mapNotNull { (key, sameKey) ->
        if (key == null || key in known) null else sameKey.singleOrNull()?.toGroup(key)
    }
    return this + single.take(missing)
}

/** The Library doesn't know how long an episode is, so the time of an anime stays 0, which shows as none. */
private fun <Key> CountedEntry.toGroup(key: Key) = StatsGroup(
    key = key,
    titles = 1,
    meanScore = scoreRaw.toDouble(),
    amount = if (type == MediaType.ANIME) 0 else progress + rewatches * (chapters ?: 0),
)
