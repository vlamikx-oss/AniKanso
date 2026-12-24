// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.domain

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class HomeRulesTest {

    private val rules = HomeRules(
        clock = object : Clock {
            override fun now(): Instant = TestStart
        },
        timeZone = TestTimeZoneProvider,
    )

    @Test
    fun onlyWhatIsWatchedOrReadIsInContinue() {
        for (status in MediaListStatus.entries) {
            for (type in MediaType.entries) {
                val inProgress = status == MediaListStatus.CURRENT || status == MediaListStatus.REPEATING
                val entry = entry(type = type).copy(status = status)
                assertEquals(if (inProgress) listOf(1) else emptyList(), continued(entry), "$status $type")
            }
        }
    }

    @Test
    fun whatIsCaughtUpIsNotInContinue() {
        val airing = entry(status = MediaStatus.RELEASING, total = 12)
        val finished = entry(status = MediaStatus.FINISHED, total = 12)
        val manga = entry(type = MediaType.MANGA, status = MediaStatus.RELEASING, total = 120)
        val cases = listOf(
            // An airing anime goes by the episodes aired so far.
            Triple("airing, one behind", airing.copy(progress = 6, airedEpisodes = 7), true),
            Triple("airing, at the aired count", airing.copy(progress = 7, airedEpisodes = 7), false),
            Triple("airing, past the aired count", airing.copy(progress = 8, airedEpisodes = 7), false),
            Triple("airing, before its premiere", airing.copy(progress = 0, airedEpisodes = 0), false),
            Triple("airing, aired count unknown", airing.copy(progress = 7, airedEpisodes = null), true),
            // Everything else goes by the total.
            Triple("finished, one behind", finished.copy(progress = 11), true),
            Triple("finished, at the total", finished.copy(progress = 12), false),
            Triple("finished, total unknown", entry(total = null).copy(progress = 500), true),
            Triple("manga, one behind", manga.copy(progress = 119), true),
            Triple("manga, at the total", manga.copy(progress = 120), false),
            Triple("manga, total unknown", entry(type = MediaType.MANGA, total = null).copy(progress = 500), true),
        )
        for ((name, entry, isIn) in cases) {
            for (status in listOf(MediaListStatus.CURRENT, MediaListStatus.REPEATING)) {
                val expected = if (isIn) listOf(1) else emptyList()
                assertEquals(expected, continued(entry.copy(status = status)), "$name, $status")
            }
        }
    }

    @Test
    fun theLastActivityComesFirstWhereverItWas() {
        val order = continued(
            entry(id = 1).copy(updatedAt = null),
            entry(id = 2).copy(updatedAt = TestStart - 3.hours),
            entry(id = 3).copy(updatedAt = TestStart - 1.hours),
            // Edited here since AniList last heard of it.
            entry(id = 4).copy(updatedAt = TestStart - 9.days, editedAt = TestStart - 2.hours),
            // Changed on another device since it was edited here.
            entry(id = 5).copy(updatedAt = TestStart, editedAt = TestStart - 9.days),
            // Added here, so AniList has no time for it.
            entry(id = 6).copy(updatedAt = null, editedAt = TestStart - 30.minutes),
        )

        assertEquals(listOf(5, 6, 3, 4, 2, 1), order)
    }

    @Test
    fun tiesGoByTheShownTitleWhateverItsCase() {
        val order = continued(
            entry(id = 1, title = MediaTitle(romaji = "A", english = "zebra", native = null)),
            entry(id = 2, title = MediaTitle(romaji = "B", english = "Fox", native = null)),
            entry(id = 4, title = MediaTitle(romaji = "C", english = "bear", native = null)),
            entry(id = 3, title = MediaTitle(romaji = "D", english = "Bear", native = null)),
        )

        assertEquals(listOf(3, 4, 2, 1), order)
    }

    @Test
    fun theNextEpisodeIsTheFirstToComeOfAnAnimeBeingWatched() {
        val soon = AiringEpisode(6, TestStart + 1.days)
        val library = library(
            entry(id = 1, next = AiringEpisode(3, TestStart + 2.days)),
            entry(id = 2, next = soon).copy(status = MediaListStatus.REPEATING),
            entry(id = 3, next = AiringEpisode(9, TestStart)),
            entry(id = 4, next = AiringEpisode(1, TestStart + 1.hours)).copy(status = MediaListStatus.PAUSED),
            entry(id = 5),
        )

        // 18:00 UTC is three in the morning of the next day in the test's time zone.
        val expected = ComingEpisode(titleOf(2), 6, soon.airingAt, LocalDateTime(2026, 1, 17, 3, 0))
        assertEquals(expected, rules.nextEpisode(library))
        assertNull(rules.nextEpisode(library(entry(id = 3, next = AiringEpisode(9, TestStart)), entry(id = 5))))
    }

    @Test
    fun theDayOfTheWeekOnlyTellsADayWithinAWeek() {
        // It is three in the morning, so 21 hours are left of the day.
        for ((wait, isInWeek) in listOf(
            6.days + 20.hours to true,
            6.days + 21.hours to false,
            30.days to false,
        )) {
            val next = rules.nextEpisode(library(entry(next = AiringEpisode(6, TestStart + wait))))
            assertEquals(isInWeek, next?.inWeek != null, "$wait")
        }
    }

    private fun continued(vararg entries: HomeEntry): List<Int> = rules.continued(library(*entries)).map { it.media.id }

    private fun library(vararg entries: HomeEntry) = HomeLibrary(
        isEmpty = false,
        entries = entries.toList(),
        titleLanguage = TitleLanguage.ENGLISH,
        scoreFormat = ScoreFormat.POINT_10,
    )

    private fun titleOf(id: Int) = MediaTitle(romaji = "Title $id", english = null, native = null)

    private fun entry(
        id: Int = 1,
        type: MediaType = MediaType.ANIME,
        status: MediaStatus = MediaStatus.FINISHED,
        total: Int? = 12,
        title: MediaTitle = titleOf(id),
        next: AiringEpisode? = null,
    ) = HomeEntry(
        media = MediaCard(
            id = id,
            type = type,
            format = null,
            status = status,
            isAdult = false,
            title = title,
            cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
            episodes = total.takeIf { type == MediaType.ANIME },
            chapters = total.takeIf { type == MediaType.MANGA },
            volumes = null,
            startYear = null,
            weightedScore = null,
            genres = emptyList(),
            nextAiringEpisode = next,
        ),
        status = MediaListStatus.CURRENT,
        progress = 3,
        scoreRaw = 0,
        airedEpisodes = null,
        updatedAt = TestStart,
        editedAt = null,
    )
}
