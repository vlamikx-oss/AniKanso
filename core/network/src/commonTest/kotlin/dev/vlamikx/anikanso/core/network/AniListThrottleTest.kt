// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import dev.vlamikx.anikanso.core.testing.ScriptedHttpEngine
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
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
    fun sendsNoMoreThan30RequestsAMinuteUntilAniListTellsItsLimit() = throttleTest {
        engine.enqueue(ScriptedAnswer(), times = 31)

        repeat(31) { send("$it") }
        scope.advanceUntilIdle()

        assertEquals(List(30) { 0.seconds } + 60.seconds, sentAfter)
    }

    @Test
    fun takesTheLimitFromAniListsLastAnswer() = throttleTest {
        engine.enqueue(ScriptedAnswer(rateLimit = 2), times = 3)

        repeat(3) {
            send("$it")
            scope.runCurrent()
        }
        scope.advanceUntilIdle()

        assertEquals(listOf(0.seconds, 0.seconds, 60.seconds), sentAfter)
    }

    @Test
    fun sendsNoMoreThanAniListSaysRemain() = throttleTest {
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
    fun ignoresWhatRemainedOnceItIs60SecondsOld() = throttleTest {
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
    fun readsTheRateLimitOfAnErrorAnswerToo() = throttleTest {
        engine.enqueue(ScriptedAnswer(status = 500, rateLimitRemaining = 0))
        engine.enqueue(ScriptedAnswer())
        send("first")
        scope.runCurrent()

        send("second")
        scope.advanceUntilIdle()

        assertEquals(listOf(0.seconds, 60.seconds), sentAfter)
    }

    @Test
    fun keepsAThirdOfTheLimitForTheNowLane() = throttleTest {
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
    fun sendsTheNowLaneFirstThoughTheLaterLaneHasWaitedLonger() = throttleTest {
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
    fun sendsARequestWithoutALaneInTheNowLane() = throttleTest {
        engine.enqueue(ScriptedAnswer(rateLimitRemaining = 1))
        engine.enqueue(ScriptedAnswer())
        send("first")
        scope.runCurrent()

        send("without a lane", lane = null)
        scope.runCurrent()

        assertEquals(listOf("first", "without a lane"), sentLabels)
    }

    @Test
    fun sendsEachLaneInTheOrderItsRequestsCame() = throttleTest {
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
    fun spendsNothingOnAWaiterThatIsCancelled() = throttleTest {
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
        val test = ThrottleTest(this, clock)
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
    fun serverClockIsAniListsDateMinusTheDevicesClock() = throttleTest {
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

@OptIn(ExperimentalCoroutinesApi::class)
private class ThrottleTest(val scope: TestScope, clock: Clock) {
    val engine = ScriptedHttpEngine(clock)
    val throttle = AniListThrottle(clock)
    private val client = createApolloClient(
        config = NetworkConfig(
            graphQlUrl = "https://graphql.anilist.co",
            userAgent = "AniKanso",
            timeout = 30.seconds,
            maxRetries = 0,
            retryDelay = 1.seconds,
            logRequests = false,
        ),
        throttle = throttle,
        dispatcher = StandardTestDispatcher(scope.testScheduler),
        engine = engine,
    )

    /** Which requests reached the server, in order, by the label they were sent with. */
    val sentLabels: List<String>
        get() = engine.requests.map { Label.find(it.body)!!.groupValues[1] }

    /** When each request reached the server, counted from the start of the test. */
    val sentAfter: List<Duration> get() = engine.requests.map { it.sentAt - TestStart }

    fun send(label: String, lane: Lane? = Lane.Now): Job = scope.launch {
        val call = client.query(TestQuery(label))
        (if (lane == null) call else call.inLane(lane)).execute()
    }
}

private fun throttleTest(test: suspend ThrottleTest.() -> Unit): TestResult = runTest {
    ThrottleTest(this, testClock()).test()
}

/** A device clock that someone sets while the app runs. */
private class AdjustableClock(private val clock: Clock) : Clock {
    var adjustment: Duration = Duration.ZERO

    override fun now(): Instant = clock.now() + adjustment
}

private val Label = Regex(""""label":"([^"]*)"""")
