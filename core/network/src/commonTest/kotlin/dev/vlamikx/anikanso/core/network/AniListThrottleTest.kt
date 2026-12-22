// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** ADR-0073's counting and lanes, one test per rule: the real client on virtual time, over a scripted server. */
@OptIn(ExperimentalCoroutinesApi::class)
class AniListThrottleTest {

    @Test
    fun sendsNoMoreThan30RequestsAMinuteUntilAniListTellsItsLimit() = networkTest {
        engine.enqueue(ScriptedAnswer(), times = 31)

        repeat(31) { send("$it") }
        scope.advanceUntilIdle()

        assertEquals(List(30) { 0.seconds } + 60.seconds, sentAfter)
    }

    @Test
    fun takesTheLimitFromAniListsLastAnswer() = networkTest {
        engine.enqueue(ScriptedAnswer(rateLimit = 2), times = 3)

        repeat(3) {
            send("$it")
            scope.runCurrent()
        }
        scope.advanceUntilIdle()

        assertEquals(listOf(0.seconds, 0.seconds, 60.seconds), sentAfter)
    }

    @Test
    fun sendsNoMoreThanAniListSaysRemain() = networkTest {
        // Another client has spent the rest of the budget.
        engine.enqueue(ScriptedAnswer(rateLimitRemaining = 1))
        engine.enqueue(ScriptedAnswer(), times = 2)
        send("first")
        scope.runCurrent()

        send("the one that remains")
        send("one too many")
        scope.runCurrent()

        assertEquals(listOf("first", "the one that remains"), sentLabels)
    }

    @Test
    fun ignoresWhatRemainedOnceItIs60SecondsOld() = networkTest {
        engine.enqueue(ScriptedAnswer(rateLimitRemaining = 0, after = 5.seconds))
        engine.enqueue(ScriptedAnswer())
        send("first")
        scope.advanceTimeBy(5.seconds)
        scope.runCurrent()

        send("second")
        scope.advanceUntilIdle()

        // Sixty seconds from the answer, not from the request.
        assertEquals(listOf(0.seconds, 65.seconds), sentAfter)
    }

    @Test
    fun readsTheRateLimitOfAnErrorAnswerToo() = networkTest {
        engine.enqueue(ScriptedAnswer(status = 500, rateLimitRemaining = 0))
        engine.enqueue(ScriptedAnswer())
        send("first")
        scope.runCurrent()

        send("second")
        scope.advanceUntilIdle()

        assertEquals(listOf(0.seconds, 60.seconds), sentAfter)
    }

    @Test
    fun keepsAThirdOfTheLimitForTheNowLane() = networkTest {
        engine.enqueue(ScriptedAnswer(rateLimit = 30, rateLimitRemaining = 11))
        engine.enqueue(ScriptedAnswer(), times = 3)
        send("first")
        scope.runCurrent()

        send("later, at 11 left", Lane.Later)
        send("later, at 10 left", Lane.Later)
        scope.runCurrent()
        send("now, at 10 left")
        scope.runCurrent()

        assertEquals(listOf("first", "later, at 11 left", "now, at 10 left"), sentLabels)
        scope.advanceUntilIdle()
        assertEquals("later, at 10 left", sentLabels.last())
        assertEquals(60.seconds, sentAfter.last())
    }

    @Test
    fun sendsTheNowLaneFirstThoughTheLaterLaneHasWaitedLonger() = networkTest {
        engine.enqueue(ScriptedAnswer(rateLimitRemaining = 0))
        engine.enqueue(ScriptedAnswer(), times = 2)
        send("first")
        scope.runCurrent()

        send("later", Lane.Later)
        scope.advanceTimeBy(10.seconds)
        send("now", Lane.Now)
        scope.advanceUntilIdle()

        assertEquals(listOf("first", "now", "later"), sentLabels)
    }

    @Test
    fun sendsARequestWithoutALaneInTheNowLane() = networkTest {
        engine.enqueue(ScriptedAnswer(rateLimitRemaining = 1))
        engine.enqueue(ScriptedAnswer())
        send("first")
        scope.runCurrent()

        send("without a lane", lane = null)
        scope.runCurrent()

        assertEquals(listOf("first", "without a lane"), sentLabels)
    }

    @Test
    fun sendsEachLaneInTheOrderItsRequestsCame() = networkTest {
        engine.enqueue(ScriptedAnswer(rateLimitRemaining = 0))
        engine.enqueue(ScriptedAnswer(), times = 6)
        send("first")
        scope.runCurrent()

        for (number in 1..3) {
            send("later $number", Lane.Later)
            send("now $number", Lane.Now)
            scope.advanceTimeBy(1.seconds)
        }
        scope.advanceUntilIdle()

        assertEquals(listOf("first", "now 1", "now 2", "now 3", "later 1", "later 2", "later 3"), sentLabels)
    }

    @Test
    fun spendsNothingOnAWaiterThatIsCancelled() = networkTest {
        engine.enqueue(ScriptedAnswer(rateLimit = 1), times = 3)
        send("first")
        scope.runCurrent()
        val cancelled = send("cancelled")
        send("next in line")
        scope.advanceTimeBy(30.seconds)

        cancelled.cancel()
        scope.advanceUntilIdle()

        assertEquals(listOf("first", "next in line"), sentLabels)
        // The limit is one a minute. Had the cancelled one been counted, this would be the second minute.
        assertEquals(listOf(0.seconds, 60.seconds), sentAfter)
    }

    @Test
    fun waitsNoLongerThanAMinuteWhenTheDevicesClockIsSetBack() = runTest {
        val clock = AdjustableClock(testClock())
        val test = NetworkTest(this, clock)
        test.engine.enqueue(ScriptedAnswer(rateLimit = 1), times = 2)
        test.send("first")
        runCurrent()

        clock.adjustment = -(5.hours)
        test.send("second")
        advanceTimeBy(1.minutes)
        runCurrent()

        assertEquals(listOf("first", "second"), test.sentLabels)
    }

    @Test
    fun aHoldLastsNoLongerThanItsLengthWhenTheDevicesClockIsSetBack() = runTest {
        val clock = AdjustableClock(testClock())
        val test = NetworkTest(this, clock)
        test.engine.enqueue(ScriptedAnswer(status = 429, retryAfter = 40.seconds))
        test.engine.enqueue(ScriptedAnswer())
        test.send("locked out")
        runCurrent()

        clock.adjustment = -(5.hours)
        test.send("wakes the throttle")
        test.engine.enqueue(ScriptedAnswer())
        advanceTimeBy(40.seconds)
        runCurrent()

        assertEquals(listOf("locked out", "locked out", "wakes the throttle"), test.sentLabels)
        assertNull(test.throttle.until.value)
    }

    @Test
    fun serverClockIsAniListsDateMinusTheDevicesClock() = networkTest {
        assertEquals(Instant.parse("2026-01-15T18:00:00Z"), TestStart)
        engine.enqueue(ScriptedAnswer(date = "Thu, 15 Jan 2026 18:01:30 GMT"))
        engine.enqueue(ScriptedAnswer(status = 500, date = "Thu, 15 Jan 2026 17:59:50 GMT"))
        assertNull(throttle.offset)

        send("a device that is slow")
        scope.runCurrent()
        assertEquals(90.seconds, throttle.offset)

        send("a device that is fast, by an error answer")
        scope.runCurrent()
        assertEquals((-10).seconds, throttle.offset)
    }
}

/** A device clock that someone sets while the app runs. */
private class AdjustableClock(private val clock: Clock) : Clock {
    var adjustment: Duration = Duration.ZERO

    override fun now(): Instant = clock.now() + adjustment
}
