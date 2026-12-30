// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.model.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals

/** The lists beside the Overview, as tables of cases: what AniList gives, and in which order it shows. */
class TopListsTest {

    @Test
    fun aTypeHasTheListsAniListCounts() {
        val cases = mapOf(
            MediaType.ANIME to
                listOf(StatsList.GENRES, StatsList.TAGS, StatsList.STAFF, StatsList.VOICE_ACTORS, StatsList.STUDIOS),
            MediaType.MANGA to listOf(StatsList.GENRES, StatsList.TAGS, StatsList.STAFF),
        )
        for ((type, expected) in cases) assertEquals(expected, StatsList.of(type), "$type")
    }

    @Test
    fun aSortGoesFromTheMostAndEqualOnesAreByName() {
        val stats = NoStats.copy(
            genres = listOf(
                StatsGroup("Romance", titles = 4, meanScore = 70.0, amount = 100),
                StatsGroup("comedy", titles = 4, meanScore = 0.0, amount = 900),
                StatsGroup("Drama", titles = 4, meanScore = 80.4, amount = 100),
                StatsGroup("Action", titles = 9, meanScore = 70.0, amount = 0),
                StatsGroup("Horror", titles = 1, meanScore = 80.5, amount = 300),
            ),
        )
        val cases = mapOf(
            StatsSort.TITLES to listOf("Action", "comedy", "Drama", "Romance", "Horror"),
            StatsSort.MEAN_SCORE to listOf("Horror", "Drama", "Action", "Romance"),
            StatsSort.AMOUNT to listOf("comedy", "Horror", "Drama", "Romance", "Action"),
        )
        assertEquals(StatsSort.entries.toSet(), cases.keys)
        for ((sort, expected) in cases) {
            assertEquals(expected, stats.top(StatsList.GENRES, sort).map { it.key.name }, "$sort")
        }
    }

    @Test
    fun aListHasTheItemsOfItsOwnKind() {
        val items = mapOf(
            StatsList.GENRES to StatsGenre("Drama"),
            StatsList.TAGS to StatsTag(1, "Food", isAdult = false),
            StatsList.STAFF to StatsPerson(2, "Someone", image = "s"),
            StatsList.VOICE_ACTORS to StatsPerson(3, "Speaker", image = null),
            StatsList.STUDIOS to StatsStudio(4, "Studio"),
        )
        val stats = NoStats.copy(
            genres = listOf(group("Drama")),
            tags = listOf(group(StatsTag(1, "Food", isAdult = false))),
            staff = listOf(group(StatsPerson(2, "Someone", image = "s"))),
            voiceActors = listOf(group(StatsPerson(3, "Speaker", image = null))),
            studios = listOf(group(StatsStudio(4, "Studio"))),
        )
        assertEquals(StatsList.entries.toSet(), items.keys)
        for ((list, item) in items) assertEquals(listOf(group(item)), stats.top(list, StatsSort.TITLES), "$list")
    }

    @Test
    fun aListEndsAfterTheFirst30OfItsOrder() {
        val genres = (1..40).map { StatsGroup("Genre $it", titles = it, meanScore = 41.0 - it, amount = 0) }
        val stats = NoStats.copy(genres = genres.shuffled())

        assertEquals((40 downTo 11).toList(), stats.top(StatsList.GENRES, StatsSort.TITLES).map { it.titles })
        assertEquals((1..30).toList(), stats.top(StatsList.GENRES, StatsSort.MEAN_SCORE).map { it.titles })
    }

    @Test
    fun aGroupWithoutTitlesIsLeftOut() {
        val stats = NoStats.copy(genres = listOf(StatsGroup("Drama", titles = 0, meanScore = 0.0, amount = 0)))

        assertEquals(emptyList(), stats.top(StatsList.GENRES, StatsSort.TITLES))
    }

    @Test
    fun aGroupWithoutAScoreHasNoPlaceByTheMeanScore() {
        val unscored = StatsGroup("Drama", titles = 9, meanScore = 0.0, amount = 48)
        val cases = mapOf(StatsSort.TITLES to 1, StatsSort.MEAN_SCORE to 0, StatsSort.AMOUNT to 1)

        assertEquals(StatsSort.entries.toSet(), cases.keys)
        for ((sort, count) in cases) {
            assertEquals(count, NoStats.copy(genres = listOf(unscored)).top(StatsList.GENRES, sort).size, "$sort")
        }
    }

    private fun <Key> group(key: Key) = StatsGroup(key, titles = 2, meanScore = 80.5, amount = 48)
}
