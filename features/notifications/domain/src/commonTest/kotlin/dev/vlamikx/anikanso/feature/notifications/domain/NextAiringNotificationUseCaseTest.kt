// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.domain

import dev.vlamikx.anikanso.core.model.LibraryEpisode
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** When the Airing notifications have to run next (ADR-0075). */
class NextAiringNotificationUseCaseTest {

    @Test
    fun itIsTheFirstEpisodeThatTheViewerWaitsFor() = nextTest(
        TestStart,
        airs(5, after = 1.hours, progress = 5),
        airs(5, after = 2.hours, status = MediaListStatus.PAUSED),
        airs(2, after = 3.hours, status = MediaListStatus.PLANNING, progress = 0),
        airs(6, after = 5.hours),
        airs(5, after = 4.hours),
    ) { told ->
        assertEquals(listOf<Instant?>(TestStart + 4.hours), told)
    }

    @Test
    fun anEpisodeThatIsOutAndNotPostedYetIsDue() = nextTest(
        TestStart - 2.hours,
        airs(4, after = (-3).hours, progress = 3),
        airs(5, after = (-1).hours),
        airs(6, after = 1.hours),
    ) { told ->
        assertEquals(listOf<Instant?>(TestStart - 1.hours), told)
    }

    @Test
    fun withoutAMarkOnlyWhatComesCounts() =
        nextTest(null, airs(5, after = (-1).hours), airs(6, after = 1.hours)) { told ->
            assertEquals(listOf<Instant?>(TestStart + 1.hours), told)
        }

    @Test
    fun aMarkFromAClockThatWasAheadHidesNothing() = nextTest(TestStart + 24.hours, airs(5, after = 1.hours)) { told ->
        assertEquals(listOf<Instant?>(TestStart + 1.hours), told)
    }

    @Test
    fun itIsSaidAgainWhenTheEpisodesChangeAndAfterEachRun() = nextTest(TestStart, airs(5, after = 2.hours)) { told ->
        stored.value = listOf(airs(5, after = 1.hours), airs(6, after = 3.hours))
        delay(1.hours)
        setPostedThrough(TestStart + 1.hours)
        delay(1.seconds)
        stored.value = emptyList()
        delay(1.seconds)

        assertEquals(listOf(TestStart + 2.hours, TestStart + 1.hours, TestStart + 3.hours, null), told)
    }

    @Test
    fun whileTheyAreOffThereIsNoneAndTurningThemOnStartsAnew() =
        nextTest(TestStart, airs(5, after = 1.hours), airs(6, after = 3.hours)) { told ->
            assertEquals(TestStart, mark.value, "they are on from the start")

            switch.value = false
            delay(2.hours)
            assertEquals(TestStart, mark.value)
            switch.value = true
            delay(1.seconds)

            assertEquals(listOf(TestStart + 1.hours, null, TestStart + 3.hours), told, "no backlog in between")
        }

    /** Gives [test] what the use case has told so far. */
    private fun nextTest(
        postedThrough: Instant?,
        vararg episodes: LibraryEpisode,
        test: suspend FakeAiringSurroundings.(told: List<Instant?>) -> Unit,
    ): TestResult = runTest {
        val around = FakeAiringSurroundings(postedThrough, *episodes)
        val told = mutableListOf<Instant?>()
        backgroundScope.launch {
            NextAiringNotificationUseCase(around, around, around, testClock())().collect { told += it }
        }
        delay(1.seconds)
        around.test(told)
    }

    private fun airs(
        episode: Int,
        after: Duration,
        status: MediaListStatus = MediaListStatus.CURRENT,
        progress: Int = 4,
    ) = aired(episode, ago = -after, status, progress)
}
