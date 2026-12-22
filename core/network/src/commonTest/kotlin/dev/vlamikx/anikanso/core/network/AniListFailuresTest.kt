// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What the throttle does when AniList answers 429 or doesn't answer, one test per rule of ADR-0073. */
@OptIn(ExperimentalCoroutinesApi::class)
class AniListFailuresTest {

    @Test
    fun holdsBothLanesAfterA429AndSendsTheRequestAgainFirst() = networkTest {
        // What AniList sends: nothing is left, and the wait is shorter than the minute the budget would take.
        engine.enqueue(TooManyRequests.copy(retryAfter = 40.seconds, rateLimit = 30, rateLimitRemaining = 0))
        engine.enqueue(ScriptedAnswer(), times = 3)
        val lockedOut = send("locked out")
        scope.runCurrent()

        send("later", Lane.Later)
        send("now")
        scope.advanceUntilIdle()

        assertEquals(listOf("locked out", "locked out", "now", "later"), sentLabels)
        assertEquals(listOf(0.seconds, 40.seconds, 40.seconds, 40.seconds), sentAfter)
        assertTrue(lockedOut.await().isSuccess)
    }

    @Test
    fun sendsALaterRequestAgainAheadOfItsLaneButBehindNow() = networkTest {
        engine.enqueue(TooManyRequests.copy(retryAfter = 40.seconds))
        engine.enqueue(ScriptedAnswer(), times = 3)
        send("later, locked out", Lane.Later)
        scope.runCurrent()

        send("later", Lane.Later)
        send("now")
        scope.advanceUntilIdle()

        assertEquals(listOf("later, locked out", "now", "later, locked out", "later"), sentLabels)
    }

    @Test
    fun keepsTheOrderOfSeveralRequestsThatGotA429() = networkTest {
        engine.enqueue(TooManyRequests.copy(after = 2.seconds))
        engine.enqueue(TooManyRequests.copy(after = 1.seconds))
        engine.enqueue(ScriptedAnswer(), times = 2)

        send("first")
        send("second")
        scope.advanceUntilIdle()

        assertEquals(listOf("first", "second", "first", "second"), sentLabels)
    }

    @Test
    fun holdsUntilTheResetByAniListsClockWithoutRetryAfter() = networkTest {
        // AniList's clock is 30 seconds ahead of the device's.
        engine.enqueue(
            TooManyRequests.copy(rateLimitReset = TestStart + 50.seconds, date = "Thu, 15 Jan 2026 18:00:30 GMT"),
        )
        engine.enqueue(ScriptedAnswer())

        send("locked out")
        scope.advanceUntilIdle()

        assertEquals(listOf(0.seconds, 20.seconds), sentAfter)
    }

    @Test
    fun holdsForAMinuteWhenThe429DoesNotTell() = networkTest {
        engine.enqueue(TooManyRequests)
        engine.enqueue(ScriptedAnswer())

        send("locked out")
        scope.advanceUntilIdle()

        assertEquals(listOf(0.seconds, 60.seconds), sentAfter)
    }

    @Test
    fun lockoutTellsWhenTheHoldEndsAndIsNullOtherwise() = networkTest {
        engine.enqueue(TooManyRequests.copy(retryAfter = 40.seconds))
        assertNull(throttle.until.value)

        val lockedOut = send("locked out")
        scope.runCurrent()
        assertEquals(TestStart + 40.seconds, throttle.until.value)

        // The lockout ends though nobody waits for it any more.
        lockedOut.cancel()
        scope.advanceTimeBy(39.seconds)
        scope.runCurrent()
        assertEquals(TestStart + 40.seconds, throttle.until.value)
        scope.advanceTimeBy(1.seconds)
        scope.runCurrent()
        assertNull(throttle.until.value)
    }

    @Test
    fun failsNowAtOnceAndPausesLaterWhileAniListIsNotAnswering() = networkTest {
        engine.enqueue(Unavailable, times = 2)
        engine.enqueue(ScriptedAnswer())
        send("the outage begins")
        scope.runCurrent()

        val now = send("now")
        send("later", Lane.Later)
        scope.runCurrent()

        assertIs<AppError.NotAnswering>(now.await().exceptionOrNull())
        assertEquals(listOf("the outage begins", "now"), sentLabels)
        scope.advanceUntilIdle()
        assertEquals("later", sentLabels.last())
        assertEquals(2.minutes, sentAfter.last())
    }

    @Test
    fun pausesLaterForRetryAfterWhenTheAnswerHasOne() = networkTest {
        engine.enqueue(Unavailable.copy(retryAfter = 20.seconds))
        engine.enqueue(ScriptedAnswer())
        send("the outage begins")
        scope.runCurrent()

        send("later", Lane.Later)
        scope.advanceUntilIdle()

        assertEquals(20.seconds, sentAfter.last())
    }

    @Test
    fun aNewRetryAfterReplacesALongerPause() = networkTest {
        engine.enqueue(Unavailable)
        engine.enqueue(Unavailable.copy(retryAfter = 20.seconds))
        engine.enqueue(ScriptedAnswer())
        send("the outage begins")
        scope.runCurrent()
        send("now")
        scope.runCurrent()

        send("later", Lane.Later)
        scope.advanceUntilIdle()

        assertEquals(20.seconds, sentAfter.last())
    }

    @Test
    fun doublesThePauseUpTo30MinutesWhileTheOutageLasts() = networkTest {
        engine.enqueue(Unavailable, times = 7)

        repeat(7) { send("$it", Lane.Later).also { scope.advanceUntilIdle() } }

        val pauses = sentAfter.zipWithNext { sent, next -> next - sent }
        assertEquals(listOf(2, 4, 8, 16, 30, 30).map { it.minutes }, pauses)
    }

    @Test
    fun countsRequestsThatFailTogetherAsOneFailure() = networkTest {
        engine.enqueue(Unavailable, times = 5)
        engine.enqueue(ScriptedAnswer())
        repeat(5) { send("together $it") }
        scope.runCurrent()

        send("later", Lane.Later)
        scope.advanceUntilIdle()

        assertEquals(2.minutes, sentAfter.last())
    }

    @Test
    fun anySuccessEndsThePauseAndStartsTheDoublingOver() = networkTest {
        engine.enqueue(Unavailable)
        engine.enqueue(ScriptedAnswer(), times = 2)
        engine.enqueue(Unavailable)
        engine.enqueue(ScriptedAnswer())
        send("the outage begins")
        scope.runCurrent()
        send("later", Lane.Later)
        scope.advanceTimeBy(10.seconds)

        send("now, a success")
        scope.runCurrent()

        assertEquals(listOf("the outage begins", "now, a success", "later"), sentLabels)
        assertEquals(10.seconds, sentAfter.last())

        send("the next outage")
        scope.runCurrent()
        send("later again", Lane.Later)
        scope.advanceUntilIdle()
        assertEquals(10.seconds + 2.minutes, sentAfter.last())
    }

    @Test
    fun a500PausesNothing() = networkTest {
        engine.enqueue(ScriptedAnswer(status = 500))
        engine.enqueue(ScriptedAnswer())
        send("a bad request")
        scope.runCurrent()

        send("later", Lane.Later)
        scope.runCurrent()

        assertEquals(listOf(Duration.ZERO, Duration.ZERO), sentAfter)
    }

    private companion object {
        val TooManyRequests = ScriptedAnswer(status = 429)
        val Unavailable = ScriptedAnswer(status = 503)
    }
}
