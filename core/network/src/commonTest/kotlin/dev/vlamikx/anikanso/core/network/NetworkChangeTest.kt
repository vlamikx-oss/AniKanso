// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import okio.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** What happens to a request when another network takes over under it, one test per rule of ADR-0073. */
@OptIn(ExperimentalCoroutinesApi::class)
class NetworkChangeTest {

    @Test
    fun aReadLeftWithoutAnAnswerIsSentAgainSoonAfterTheChange() = networkTest {
        engine.enqueue(Hangs)
        engine.enqueue(ScriptedAnswer())
        val read = send("read")

        scope.advanceTimeBy(1.seconds)
        network.change()
        assertTrue(read.await().isSuccess)

        assertEquals(listOf("read", "read"), sentLabels)
        assertEquals(listOf(0.seconds, 3.seconds), sentAfter)
    }

    @Test
    fun aReadAnsweredSoonAfterTheChangeIsNotSentAgain() = networkTest {
        engine.enqueue(ScriptedAnswer(after = 2.seconds))
        val read = send("read")

        scope.advanceTimeBy(1.seconds)
        network.change()

        assertTrue(read.await().isSuccess)
        scope.advanceUntilIdle()
        assertEquals(listOf("read"), sentLabels)
    }

    @Test
    fun aReadThatFailsAfterTheChangeIsSentAgainAtOnce() = networkTest {
        engine.enqueue(ScriptedAnswer(after = 2.seconds, failure = IOException("connection abort")))
        engine.enqueue(ScriptedAnswer())
        val read = send("read")

        scope.advanceTimeBy(1.seconds)
        network.change()

        assertTrue(read.await().isSuccess)
        assertEquals(listOf(0.seconds, 2.seconds), sentAfter)
    }

    /** Android closes the connections of a Wi-Fi that goes just before it tells that mobile data took over. */
    @Test
    fun aReadDroppedJustBeforeTheChangeIsSentAgain() = networkTest {
        engine.enqueue(ScriptedAnswer(after = 1.seconds, failure = IOException("connection abort")))
        engine.enqueue(ScriptedAnswer())
        val read = send("read")

        scope.advanceTimeBy(1.5.seconds)
        network.change()

        assertTrue(read.await().isSuccess)
        assertEquals(listOf(0.seconds, 1.5.seconds), sentAfter)
    }

    /** Mobile data is often there a few seconds before the Wi-Fi. */
    @Test
    fun aReadIsSentAgainForEachChange() = networkTest {
        engine.enqueue(Hangs, times = 2)
        engine.enqueue(ScriptedAnswer())
        val read = send("read")
        scope.runCurrent()

        network.change()
        scope.advanceTimeBy(10.seconds)
        network.change()

        assertTrue(read.await().isSuccess)
        assertEquals(listOf(0.seconds, 2.seconds, 12.seconds), sentAfter)
    }

    @Test
    fun changesCloseTogetherCountAsOne() = networkTest {
        engine.enqueue(Hangs)
        engine.enqueue(ScriptedAnswer())
        val read = send("read")

        scope.advanceTimeBy(1.seconds)
        network.change()
        scope.advanceTimeBy(1.seconds)
        network.change()

        assertTrue(read.await().isSuccess)
        assertEquals(listOf(0.seconds, 4.seconds), sentAfter)
    }

    @Test
    fun aReadThatFailsWithoutAChangeIsNotSentAgain() = networkTest {
        engine.enqueue(ScriptedAnswer(after = 30.seconds, failure = IOException("timeout")))

        assertIs<AppError.Network>(send("read").await().exceptionOrNull())

        assertEquals(listOf("read"), sentLabels)
    }

    @Test
    fun anErrorOfTheServerAfterTheChangeIsNotSentAgain() = networkTest {
        engine.enqueue(ScriptedAnswer(status = 500, after = 1.seconds))
        val read = send("read")
        scope.runCurrent()
        network.change()

        assertIs<AppError.Http>(read.await().exceptionOrNull())

        assertEquals(listOf("read"), sentLabels)
    }

    @Test
    fun aMutationIsNeverSentAgain() = networkTest {
        engine.enqueue(ScriptedAnswer(after = 30.seconds, failure = IOException("timeout")))
        val edit = sendMutation("edit")

        scope.advanceTimeBy(1.seconds)
        network.change()

        assertIs<AppError.Network>(edit.await().exceptionOrNull())
        assertEquals(listOf("edit"), sentLabels)
    }

    /** The budget is spent twice, because AniList may have counted both. */
    @Test
    fun sendingAgainWaitsForTheBudget() = networkTest {
        engine.enqueue(ScriptedAnswer(rateLimit = 30, rateLimitRemaining = 1))
        engine.enqueue(Hangs)
        engine.enqueue(ScriptedAnswer())
        send("first").await()
        val read = send("read")
        scope.runCurrent()

        network.change()

        assertTrue(read.await().isSuccess)
        assertEquals(listOf(0.seconds, 0.seconds, 60.seconds), sentAfter)
    }

    @Test
    fun aReadWaitingForItsTurnKeepsItsPlace() = networkTest {
        engine.enqueue(ScriptedAnswer(rateLimitRemaining = 0))
        engine.enqueue(ScriptedAnswer(), times = 2)
        send("first").await()
        val waiting = listOf(send("second"), send("third"))
        scope.runCurrent()

        network.change()

        assertTrue(waiting.map { it.await() }.all { it.isSuccess })
        assertEquals(listOf("first", "second", "third"), sentLabels)
    }

    @Test
    fun aCallerThatLeavesIsNotSentAgain() = networkTest {
        engine.enqueue(Hangs)
        val read: Deferred<*> = send("read")
        scope.advanceTimeBy(1.seconds)
        network.change()

        read.cancel()
        scope.advanceUntilIdle()

        assertEquals(listOf("read"), sentLabels)
    }

    @Test
    fun anAnimeThemesReadIsSentAgainToo() = networkTest {
        animeThemesEngine.enqueue(Hangs)
        animeThemesEngine.enqueue(ScriptedAnswer())
        val read = sendToAnimeThemes("songs")

        scope.advanceTimeBy(1.seconds)
        network.change()

        assertTrue(read.await().isSuccess)
        assertEquals(listOf(0.seconds, 3.seconds), animeThemesEngine.sentAfter)
    }

    private companion object {
        /** Longer than the real engine's timeout. */
        val Hangs = ScriptedAnswer(after = 90.seconds)
    }
}
