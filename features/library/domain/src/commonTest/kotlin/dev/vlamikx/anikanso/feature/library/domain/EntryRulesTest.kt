// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaListStatus.COMPLETED
import dev.vlamikx.anikanso.core.model.MediaListStatus.CURRENT
import dev.vlamikx.anikanso.core.model.MediaListStatus.DROPPED
import dev.vlamikx.anikanso.core.model.MediaListStatus.PAUSED
import dev.vlamikx.anikanso.core.model.MediaListStatus.PLANNING
import dev.vlamikx.anikanso.core.model.MediaListStatus.REPEATING
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The rules of +1, a table for each. It is already the 16th in the test's time zone, and still the 15th in UTC. */
class EntryRulesTest {

    private val today = PartialDate(2026, 1, 16)
    private val someYear = PartialDate(2019, null, null)
    private val anime = media(MediaType.ANIME, episodes = 12)
    private val manga = media(MediaType.MANGA, chapters = 40, volumes = 5)
    private val airing = anime.copy(status = MediaStatus.RELEASING)

    @Test
    fun plusOneCountsAndPutsTheEntryUnderWay() = check(
        Case(entry(CURRENT, 3), anime, entry(CURRENT, 4)),
        Case(entry(REPEATING, 3), anime, entry(REPEATING, 4)),
        Case(entry(PAUSED, 3), anime, entry(CURRENT, 4)),
        Case(entry(DROPPED, 0), anime, entry(CURRENT, 1)),
        Case(entry(CURRENT, 3), manga, entry(CURRENT, 4)),
    )

    @Test
    fun onlyAnEntryInPlanningStartsAndADateThatIsSetStays() = check(
        Case(entry(PLANNING, 0), anime, entry(CURRENT, 1, startedOn = today)),
        Case(entry(PLANNING, 0, startedOn = someYear), anime, entry(CURRENT, 1, startedOn = someYear)),
        // An only episode starts and completes it.
        Case(entry(PLANNING, 0), media(episodes = 1), entry(COMPLETED, 1, startedOn = today, completedOn = today)),
    )

    @Test
    fun theLastOneCompletesTheEntry() = check(
        Case(entry(CURRENT, 11), anime, entry(COMPLETED, 12, completedOn = today)),
        Case(entry(CURRENT, 11, completedOn = someYear), anime, entry(COMPLETED, 12, completedOn = someYear)),
        Case(entry(PAUSED, 11), anime, entry(COMPLETED, 12, completedOn = today)),
        Case(entry(CURRENT, 39, volumes = 2), manga, entry(COMPLETED, 40, volumes = 5, completedOn = today)),
        Case(
            entry(CURRENT, 39, volumes = 2),
            manga.copy(volumes = null),
            entry(COMPLETED, 40, volumes = 2, completedOn = today),
        ),
        Case(entry(CURRENT, 11), airing, entry(COMPLETED, 12, completedOn = today), aired = 12),
    )

    @Test
    fun aFinishedRewatchCounts() = check(
        Case(
            entry(REPEATING, 11, rewatches = 2, completedOn = someYear),
            anime,
            entry(COMPLETED, 12, rewatches = 3, completedOn = someYear),
        ),
    )

    @Test
    fun nothingChangesOnceNothingMoreIsOut() = check(
        Case(entry(COMPLETED, 12), anime, null),
        Case(entry(COMPLETED, 3), anime, null),
        Case(entry(CURRENT, 12), anime, null),
        Case(entry(CURRENT, 7), airing, null, aired = 7),
        Case(entry(PLANNING, 0), airing, null, aired = 0),
        Case(entry(CURRENT, 9), airing.copy(episodes = null), null, aired = 7),
    )

    @Test
    fun withNoKnownEndItGoesOn() = check(
        Case(entry(CURRENT, 900), media(episodes = null), entry(CURRENT, 901)),
        Case(entry(CURRENT, 6), airing.copy(episodes = null), entry(CURRENT, 7), aired = 7),
        Case(entry(CURRENT, 6), airing, entry(CURRENT, 7), aired = null),
    )

    private class Case(val entry: TrackedEntry, val media: MediaCard, val after: TrackedEntry?, val aired: Int? = null)

    private fun check(vararg cases: Case) = runTest {
        val rules = EntryRules(testClock(), TestTimeZoneProvider)
        for (case in cases) {
            assertEquals(case.after, rules.plusOne(case.entry, case.media, case.aired), "${case.entry}")
        }
    }

    private fun entry(
        status: MediaListStatus,
        progress: Int,
        volumes: Int = 0,
        rewatches: Int = 0,
        startedOn: PartialDate? = null,
        completedOn: PartialDate? = null,
    ) = TrackedEntry(status, progress, volumes, rewatches, startedOn, completedOn)

    private fun media(
        type: MediaType = MediaType.ANIME,
        episodes: Int? = null,
        chapters: Int? = null,
        volumes: Int? = null,
    ) = MediaCard(
        id = 1,
        type = type,
        format = null,
        status = MediaStatus.FINISHED,
        isAdult = false,
        title = MediaTitle(romaji = "Title", english = null, native = null),
        cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
        episodes = episodes,
        chapters = chapters,
        volumes = volumes,
        startYear = null,
        weightedScore = null,
        genres = emptyList(),
        nextAiringEpisode = null,
    )
}
