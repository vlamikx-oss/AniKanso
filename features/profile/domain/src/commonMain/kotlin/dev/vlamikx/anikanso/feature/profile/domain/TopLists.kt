// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.model.MediaType

/** A list of the Stats, in the order of its tabs. */
enum class StatsList {
    GENRES,
    TAGS,
    STAFF,
    VOICE_ACTORS,
    STUDIOS,
    ;

    companion object {
        /** The lists of the [type]. AniList counts voice actors and studios of anime alone. */
        fun of(type: MediaType): List<StatsList> = when (type) {
            MediaType.ANIME -> entries
            MediaType.MANGA -> listOf(GENRES, TAGS, STAFF)
        }
    }
}

/** What puts a [StatsList] in its order, the most first. */
enum class StatsSort {
    TITLES,
    MEAN_SCORE,

    /** The time watched, or the chapters read. */
    AMOUNT,
}

/**
 * The first [TOP_COUNT] groups of the [list] by [sort]. Those that are equal in it are in the order of their names. By the
 * mean score there are only those with a score: the others have no place among them.
 */
fun TypeStats.top(list: StatsList, sort: StatsSort): List<StatsGroup<StatsItem>> =
    groupsOf(list)
        .filter { it.titles > 0 && (sort != StatsSort.MEAN_SCORE || it.meanScore > 0) }
        .sortedWith(sort.order)
        .take(TOP_COUNT)

private fun TypeStats.groupsOf(list: StatsList): List<StatsGroup<StatsItem>> = when (list) {
    StatsList.GENRES -> genres.map { StatsGroup(StatsGenre(it.key), it.titles, it.meanScore, it.amount) }
    StatsList.TAGS -> tags
    StatsList.STAFF -> staff
    StatsList.VOICE_ACTORS -> voiceActors
    StatsList.STUDIOS -> studios
}

private val StatsSort.order: Comparator<StatsGroup<StatsItem>>
    get() = when (this) {
        StatsSort.TITLES -> compareByDescending<StatsGroup<StatsItem>> { it.titles }
        StatsSort.MEAN_SCORE -> compareByDescending { it.meanScore }
        StatsSort.AMOUNT -> compareByDescending { it.amount }
    }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.key.name }

/** AniList gives no more of a list than this either: those with the most titles. */
private const val TOP_COUNT = 30
