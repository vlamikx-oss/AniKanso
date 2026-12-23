// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** How identical requests in flight share one, one test per rule of ADR-0073. */
@OptIn(ExperimentalCoroutinesApi::class)
class InFlightQueriesTest {

    @Test
    fun identicalQueriesInFlightShareOneRequest() = networkTest {
        engine.enqueue(SlowAnswer)

        val first = send("same")
        scope.advanceTimeBy(1.seconds)
        val second = send("same")

        assertTrue(first.await().isSuccess)
        assertTrue(second.await().isSuccess)
        assertEquals(listOf("same"), sentLabels)
    }

    @Test
    fun queriesWithOtherVariablesAreNotShared() = networkTest {
        engine.enqueue(SlowAnswer, times = 2)

        send("one")
        send("another")
        scope.advanceUntilIdle()

        assertEquals(listOf("one", "another"), sentLabels)
    }

    @Test
    fun aQueryAfterTheAnswerIsSentAgain() = networkTest {
        engine.enqueue(ScriptedAnswer(), times = 2)

        send("same").await()
        send("same").await()

        assertEquals(listOf("same", "same"), sentLabels)
    }

    /** The answer says whose token it was sent with. */
    @Test
    fun aQueryWithACandidateTokenIsNotShared() = networkTest {
        engine.enqueue(SlowAnswer, times = 3)

        send("same")
        sendWithCandidate("one", "same")
        sendWithCandidate("another", "same")
        scope.advanceUntilIdle()

        assertEquals(listOf("same", "same", "same"), sentLabels)
    }

    @Test
    fun mutationsAreNeverShared() = networkTest {
        engine.enqueue(SlowAnswer, times = 2)

        sendMutation("same")
        sendMutation("same")
        scope.advanceUntilIdle()

        assertEquals(listOf("same", "same"), sentLabels)
    }

    @Test
    fun aNowWaiterMovesTheSharedRequestToNow() = networkTest {
        // Enough for Now, too little for Later.
        engine.enqueue(ScriptedAnswer(rateLimit = 30, rateLimitRemaining = 10))
        engine.enqueue(ScriptedAnswer())
        send("first")
        scope.runCurrent()
        val later = send("same", Lane.Later)
        scope.runCurrent()
        assertEquals(listOf("first"), sentLabels)

        val now = send("same", Lane.Now)
        scope.runCurrent()

        assertEquals(listOf("first", "same"), sentLabels)
        assertTrue(now.await().isSuccess)
        assertTrue(later.await().isSuccess)
    }

    @Test
    fun oneWaitersCancellationLeavesTheOthers() = networkTest {
        engine.enqueue(SlowAnswer)
        val cancelled = send("same")
        val other = send("same")
        scope.advanceTimeBy(1.seconds)

        cancelled.cancel()

        assertTrue(other.await().isSuccess)
        assertEquals(listOf("same"), sentLabels)
    }

    @Test
    fun theRequestIsCancelledOnceEveryWaiterIsGone() = networkTest {
        engine.enqueue(ScriptedAnswer(rateLimitRemaining = 0))
        engine.enqueue(ScriptedAnswer())
        send("first")
        scope.runCurrent()
        val waiters = List(2) { send("same") }
        scope.runCurrent()

        waiters.forEach { it.cancel() }
        scope.advanceUntilIdle()

        assertEquals(listOf("first"), sentLabels)
    }

    @Test
    fun aQueryAfterEveryWaiterLeftGetsARequestOfItsOwn() = networkTest {
        engine.enqueue(SlowAnswer, times = 2)
        val cancelled = send("same")
        scope.advanceTimeBy(1.seconds)

        cancelled.cancel()
        scope.runCurrent()

        assertTrue(send("same").await().isSuccess)
        assertEquals(listOf("same", "same"), sentLabels)
    }

    private companion object {
        val SlowAnswer = ScriptedAnswer(after = 5.seconds)
    }
}
