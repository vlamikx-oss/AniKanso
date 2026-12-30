// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.model.MediaListStatus

/**
 * These Stats with the groups of each chart in the order the Overview shows them: scores, lengths and years go up,
 * formats and countries start with the most titles. The statuses are all there in the order of the Library's tabs, also
 * one without titles, so that each keeps its colour.
 */
fun TypeStats.inOverviewOrder(): TypeStats = copy(
    scores = scores.withTitles().sortedBy { it.key },
    lengths = lengths.withTitles().sortedBy { firstOfLength(it.key) },
    statuses = StatusOrder.map { status ->
        statuses.find { it.key == status }?.withoutPlannedAmount() ?: StatsGroup(status, titles = 0, 0.0, amount = 0)
    },
    formats = formats.withTitles().sortedByDescending { it.titles },
    countries = countries.withTitles().sortedByDescending { it.titles },
    releaseYears = releaseYears.withTitles().sortedBy { it.key },
    startYears = startYears.withTitles().sortedBy { it.key },
)

/** The shortest length of AniList's bucket [key]: 7 for "7-16", and 101 for "101+". */
fun firstOfLength(key: String): Int = key.takeWhile { it.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE

/** The longest length of the bucket [key]: 16 for "7-16". One without an end, such as "101+", gives its shortest. */
fun lastOfLength(key: String): Int = key.substringAfter('-').takeWhile { it.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE

private fun <Key> List<StatsGroup<Key>>.withTitles() = filter { it.titles > 0 }

/** Of planned titles AniList counts how long they would take. Nobody has watched or read that. */
private fun StatsGroup<MediaListStatus>.withoutPlannedAmount() =
    if (key == MediaListStatus.PLANNING) copy(amount = 0) else this

private val StatusOrder = listOf(
    MediaListStatus.CURRENT,
    MediaListStatus.REPEATING,
    MediaListStatus.PLANNING,
    MediaListStatus.COMPLETED,
    MediaListStatus.PAUSED,
    MediaListStatus.DROPPED,
)
