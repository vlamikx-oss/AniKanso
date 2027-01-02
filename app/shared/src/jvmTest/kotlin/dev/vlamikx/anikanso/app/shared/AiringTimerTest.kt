// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The desktop posts an Airing notification as the episode airs (ADR-0071, ADR-0075), with no Sync: [BackgroundWork] starts
 * and stops the timer, the database is real and the clock is virtual.
 */
class AiringTimerTest {

    @Test
    fun `each episode posts as it airs`() = timerTest {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 1.hours)
        airs(1, episode = 2, after = 3.hours)

        delay(1.hours - 1.seconds)
        assertEquals(emptyList(), posted)
        delay(1.seconds + AMoment)
        assertEquals(listOf("1-1"), posted)

        delay(2.hours - 1.seconds)
        assertEquals(listOf("1-1"), posted)
        delay(1.seconds)
        assertEquals(listOf("1-1", "1-2"), posted)
    }

    @Test
    fun `it is set again when an episode moves, or is watched already`() = timerTest {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 5.hours)
        delay(10.minutes)

        airs(1, episode = 1, after = 1.hours)
        airs(1, episode = 2, after = 2.hours)
        delay(50.minutes + AMoment)
        assertEquals(listOf("1-1"), posted)

        store(anime(1), progress = 2)
        airs(1, episode = 3, after = 3.hours)
        delay(1.hours)
        assertEquals(TestStart + 1.hours, postedThrough(), "nothing to wait for then")
        delay(1.hours)
        assertEquals(listOf("1-1", "1-3"), posted)
    }

    @Test
    fun `a Sync that posts first sets it for the next one`() = timerTest {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 1.hours)
        airs(1, episode = 2, after = 2.hours)
        delay(30.minutes)

        sync()
        delay(1.hours + 30.minutes + AMoment)

        assertEquals(listOf("1-1", "1-2"), posted)
    }

    @Test
    fun `a logout stops it, and a login starts it`() = timerTest {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 1.hours)
        airs(1, episode = 2, after = 3.hours)
        delay(30.minutes)

        session.state.value = SessionState.Guest
        delay(1.hours)
        assertEquals(TestStart, postedThrough(), "it didn't run")

        logIn()
        session.state.value = SessionState.LoggedIn(VIEWER_ID)
        delay(2.hours)
        assertEquals(listOf("1-2"), posted)
    }

    @Test
    fun `switching them off stops it, and switching them on starts it with no backlog`() = timerTest {
        store(anime(1), progress = 0)
        for (episode in 1..3) airs(1, episode, after = episode.hours)
        delay(1.hours + AMoment)
        assertEquals(listOf("1-1"), posted)

        graph.deviceSettings.setAiringNotifications(false).getOrThrow()
        delay(1.hours + 30.minutes)
        assertEquals(TestStart + 1.hours, postedThrough(), "it didn't run")

        graph.deviceSettings.setAiringNotifications(true).getOrThrow()
        delay(30.minutes)
        assertEquals(listOf("1-1", "1-3"), posted)
    }

    @Test
    fun `the regular check posts what the timer is late for after a suspend`() = timerTest {
        SyncTriggers(
            { noSteps() },
            graph.connectivity,
            { graph.libraryOutbox },
            { graph.airingRuns },
            clock,
            dispatchers,
        ).startOnDesktop(scope)
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 3.hours)
        delay(1.minutes)

        clock.suspended += 4.hours
        delay(13.minutes)
        assertEquals(emptyList(), posted)
        delay(2.minutes)

        assertEquals(listOf("1-1"), posted)
    }

    /** They may have watched it on their phone. */
    @Test
    fun `what aired while the app was closed is left to the launch's Sync`() = airingTest {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 1.hours)
        airs(1, episode = 2, after = 3.hours)
        delay(2.hours)

        withTimer {
            delay(1.minutes)
            assertEquals(emptyList(), posted)
            store(anime(1), progress = 1)
            sync()
            delay(1.hours)
        }

        assertEquals(listOf("1-2"), posted)
    }

    @Test
    fun `the app has one, which does nothing in the Offline sample`() = airingTest {
        assertEquals(1, graph.backgroundJobs.count { it is AiringTimer })
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 1.hours)

        delay(2.hours)

        assertEquals(TestStart, postedThrough())
    }

    /** Runs [test] with the background work of a live app, whose one job is the timer. */
    private fun timerTest(test: suspend AiringTest.() -> Unit): TestResult = airingTest { withTimer(test) }

    private suspend fun AiringTest.withTimer(test: suspend AiringTest.() -> Unit) {
        val live = BuildInfo(
            debug = false,
            offlineSample = false,
            aniListClientId = "1",
            versionName = "0.1.0",
            versionCode = 1000,
        )
        val timer = AiringTimer(graph.nextAiringNotification, graph.airingRuns, live, clock, dispatchers)
        BackgroundWork(session, { noSteps() }, { setOf(timer) }, { emptySet() }, dispatchers).start(scope)
        try {
            test()
        } finally {
            timer.stop()
        }
    }

    /** Nobody's Sync: the graph's would fetch the Offline sample's Library. */
    private fun AiringTest.noSteps() = SyncRunner(emptySet(), session, {}, clock, dispatchers)

    private companion object {
        val AMoment = 1.seconds / 1000
    }
}
