// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import kotlin.test.Test
import kotlin.test.assertEquals

/** The order of the charts' groups, which AniList gives in none. */
class OverviewTest {

    @Test
    fun scoresLengthsAndYearsGoUp() {
        val ordered = NoStats.copy(
            scores = groups(100, 45, 90),
            lengths = groups("101+", "17-28", "1", "7-16", "2-6"),
            releaseYears = groups(2024, 1998, 2013),
            startYears = groups(2020, 2019),
        ).inOverviewOrder()

        assertEquals(listOf(45, 90, 100), ordered.scores.map { it.key })
        assertEquals(listOf("1", "2-6", "7-16", "17-28", "101+"), ordered.lengths.map { it.key })
        assertEquals(listOf(1998, 2013, 2024), ordered.releaseYears.map { it.key })
        assertEquals(listOf(2019, 2020), ordered.startYears.map { it.key })
    }

    @Test
    fun formatsAndCountriesStartWithTheMostTitles() {
        val ordered = NoStats.copy(
            formats = listOf(group(MediaFormat.OVA, 1), group(MediaFormat.TV, 20), group(MediaFormat.MOVIE, 4)),
            countries = listOf(group("KR", titles = 2), group("JP", 23)),
        ).inOverviewOrder()

        assertEquals(listOf(MediaFormat.TV, MediaFormat.MOVIE, MediaFormat.OVA), ordered.formats.map { it.key })
        assertEquals(listOf("JP", "KR"), ordered.countries.map { it.key })
    }

    @Test
    fun aGroupWithoutTitlesIsLeftOutExceptAmongTheStatuses() {
        val ordered = NoStats.copy(
            scores = listOf(group(50, titles = 0), group(80, 3)),
            statuses = listOf(group(MediaListStatus.DROPPED, titles = 1), group(MediaListStatus.CURRENT, 5)),
        ).inOverviewOrder()

        assertEquals(listOf(80), ordered.scores.map { it.key })
        assertEquals(
            listOf(
                MediaListStatus.CURRENT to 5,
                MediaListStatus.REPEATING to 0,
                MediaListStatus.PLANNING to 0,
                MediaListStatus.COMPLETED to 0,
                MediaListStatus.PAUSED to 0,
                MediaListStatus.DROPPED to 1,
            ),
            ordered.statuses.map { it.key to it.titles },
        )
    }

    @Test
    fun plannedTitlesHaveNoTimeYet() {
        val ordered = NoStats.copy(
            statuses = listOf(group(MediaListStatus.PLANNING, titles = 67), group(MediaListStatus.CURRENT, 17)),
        ).inOverviewOrder()

        assertEquals(
            mapOf(MediaListStatus.CURRENT to AMOUNT, MediaListStatus.PLANNING to 0),
            ordered.statuses.filter { it.titles > 0 }.associate { it.key to it.amount },
        )
    }

    @Test
    fun aLengthHasTwoEnds() {
        val cases = listOf("1" to (1 to 1), "7-16" to (7 to 16), "101+" to (101 to 101))
        for ((key, ends) in cases) assertEquals(ends, firstOfLength(key) to lastOfLength(key), key)
    }

    private fun <Key> groups(vararg keys: Key) = keys.map { group(it, titles = 2) }

    private fun <Key> group(key: Key, titles: Int) = StatsGroup(key, titles, meanScore = 80.0, AMOUNT)
}

private const val AMOUNT = 48

internal val NoStats = TypeStats(
    titles = 0,
    meanScore = 0.0,
    standardDeviation = 0.0,
    minutesWatched = 0,
    episodesWatched = 0,
    chaptersRead = 0,
    volumesRead = 0,
    scores = emptyList(),
    lengths = emptyList(),
    statuses = emptyList(),
    formats = emptyList(),
    countries = emptyList(),
    releaseYears = emptyList(),
    startYears = emptyList(),
    genres = emptyList(),
    tags = emptyList(),
    staff = emptyList(),
    voiceActors = emptyList(),
    studios = emptyList(),
)
