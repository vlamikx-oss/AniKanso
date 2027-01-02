// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.domain

import dev.vlamikx.anikanso.core.model.LibraryEpisode
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The rule of who gets an Airing notification (ADR-0075), one case after another. */
class PostAiringNotificationsUseCaseTest {

    private class Case(val episode: LibraryEpisode, val posts: Boolean, val why: String)

    @Test
    fun eachEpisodeByItself() {
        val cases = listOf(
            Case(aired(), posts = true, "watched"),
            Case(aired(status = MediaListStatus.REPEATING), posts = true, "rewatched"),
            Case(aired(status = MediaListStatus.PLANNING), posts = false, "planned"),
            Case(aired(episode = 1, progress = 0, status = MediaListStatus.PLANNING), posts = true, "a premiere"),
            Case(aired(status = MediaListStatus.PAUSED), posts = false, "paused"),
            Case(aired(status = MediaListStatus.DROPPED), posts = false, "dropped"),
            Case(aired(status = MediaListStatus.COMPLETED), posts = false, "completed"),
            Case(aired(progress = 5), posts = false, "watched already"),
            Case(aired(progress = 4), posts = true, "the next one"),
            Case(aired(ago = Duration.ZERO), posts = true, "right now"),
            Case(aired(ago = (-1).seconds), posts = false, "not yet"),
            Case(aired(ago = 24.hours), posts = true, "a day ago"),
            Case(aired(ago = 24.hours + 1.seconds), posts = false, "over a day ago"),
        )
        for (case in cases) {
            ruleTest(postedThrough = TestStart - 48.hours, case.episode) { run ->
                run()

                assertEquals(case.posts, posted.isNotEmpty(), case.why)
            }
        }
    }

    @Test
    fun onlyWhatAiredAfterTheMarkPostsAndTheMarkMovesToNow() = ruleTest(
        postedThrough = TestStart - 1.hours,
        aired(ago = 1.hours),
        aired(6, ago = 1.hours - 1.seconds),
    ) { run ->
        run()

        assertEquals(listOf("6"), posted)
        assertEquals(TestStart, mark.value)
    }

    @Test
    fun withTheSwitchOffOnlyTheMarkMoves() = ruleTest(postedThrough = TestStart - 2.hours, aired()) { run ->
        switch.value = false

        run()

        assertEquals(emptyList(), posted)
        assertEquals(TestStart, mark.value)
    }

    @Test
    fun threePostOneEachAndFourBecomeOne() {
        val four = (5..8).map { aired(it, episodes = 6) }.toTypedArray()
        ruleTest(postedThrough = TestStart - 2.hours, *four.copyOf(3).requireNoNulls()) { run ->
            run()
            assertEquals(listOf("5", "6 final", "7"), posted)
        }
        ruleTest(postedThrough = TestStart - 2.hours, *four) { run ->
            run()
            assertEquals(listOf("combined 5, 6, 7, 8"), posted)
        }
    }

    /** A Sync and a timer may run it at the same moment. */
    @Test
    fun twoRunsAtOncePostAnEpisodeOnce() = ruleTest(postedThrough = TestStart - 2.hours, aired()) { run ->
        postTakes = 10.seconds

        coroutineScope { repeat(2) { launch { run() } } }

        assertEquals(listOf("5"), posted)
    }

    private fun ruleTest(
        postedThrough: Instant,
        vararg episodes: LibraryEpisode,
        test: suspend FakeAiringSurroundings.(run: suspend () -> Unit) -> Unit,
    ): TestResult = runTest {
        val rule = FakeAiringSurroundings(postedThrough, *episodes)
        val post = PostAiringNotificationsUseCase(rule, rule, rule, rule, testClock())
        rule.test { post() }
    }
}
