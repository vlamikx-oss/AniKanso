// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.http.HttpMethod
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * What goes to AnimeThemes.moe and how its limiter counts and waits (ADR-0079), one test per rule: the real client on
 * virtual time, over a scripted server.
 */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class AnimeThemesClientTest {

    @Test
    fun postsJsonWithTheAppsNameAndVersionAndNoToken() = networkTest {
        tokens.token = "secret"
        animeThemesEngine.enqueue(ScriptedAnswer())

        sendToAnimeThemes("themes").await()

        val request = animeThemesEngine.requests.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("https://graphql.animethemes.moe", request.url)
        assertEquals("application/json", request.contentType)
        assertEquals("AniKanso/0.1.0", request.header("User-Agent"))
        assertEquals(null, request.header("Authorization"))
    }

    @Test
    fun aniListsThrottleNeverCountsItsRequests() = networkTest {
        engine.enqueue(ScriptedAnswer(), times = 30)
        // What it says is left is no word on AniList.
        animeThemesEngine.enqueue(ScriptedAnswer(rateLimitRemaining = 50), times = 40)

        repeat(40) { sendToAnimeThemes("$it") }
        scope.runCurrent()
        repeat(30) { send("$it") }
        scope.runCurrent()

        assertEquals(40, animeThemesEngine.requests.size)
        assertEquals(List(30) { 0.seconds }, sentAfter)
    }

    @Test
    fun a429OfItsServerDoesNotHoldAniList() = networkTest {
        engine.enqueue(ScriptedAnswer())
        animeThemesEngine.enqueue(ScriptedAnswer(status = 429, retryAfter = 30.seconds))
        sendToAnimeThemes("locked out")
        scope.runCurrent()

        send("AniList's")
        scope.runCurrent()

        assertEquals(null, throttle.until.value)
        assertEquals(listOf(0.seconds), sentAfter)
        scope.coroutineContext.cancelChildren()
    }

    @Test
    fun sendsNoMoreThan90RequestsAMinuteUntilAnAnswerTellsTheLimit() = networkTest {
        animeThemesEngine.enqueue(ScriptedAnswer(), times = 91)

        repeat(91) { sendToAnimeThemes("$it") }
        scope.advanceUntilIdle()

        assertEquals(List(90) { 0.seconds } + 60.seconds, animeThemesEngine.sentAfter)
    }

    @Test
    fun takesTheLimitFromTheLastAnswer() = networkTest {
        animeThemesEngine.enqueue(ScriptedAnswer(rateLimit = 2), times = 3)

        repeat(3) {
            sendToAnimeThemes("$it")
            scope.runCurrent()
        }
        scope.advanceUntilIdle()

        assertEquals(listOf(0.seconds, 0.seconds, 60.seconds), animeThemesEngine.sentAfter)
    }

    @Test
    fun sendsNoMoreThanTheAnswerSaysRemainAndTheFirstInLineFirst() = networkTest {
        animeThemesEngine.enqueue(ScriptedAnswer(rateLimitRemaining = 1))
        animeThemesEngine.enqueue(ScriptedAnswer(), times = 3)
        sendToAnimeThemes("first")
        scope.runCurrent()

        for (label in listOf("second", "third", "fourth")) sendToAnimeThemes(label)
        scope.runCurrent()

        assertEquals(listOf("first", "second"), animeThemesEngine.labels)
        scope.advanceUntilIdle()
        assertEquals(listOf("first", "second", "third", "fourth"), animeThemesEngine.labels)
        assertEquals(60.seconds, animeThemesEngine.sentAfter[2])
    }

    @Test
    fun spendsNothingOnAWaiterThatIsCancelled() = networkTest {
        animeThemesEngine.enqueue(ScriptedAnswer(rateLimit = 1), times = 2)
        sendToAnimeThemes("first")
        scope.runCurrent()
        val cancelled = sendToAnimeThemes("cancelled")
        sendToAnimeThemes("next in line")
        scope.advanceTimeBy(30.seconds)

        cancelled.cancel()
        scope.advanceUntilIdle()

        assertEquals(listOf("first", "next in line"), animeThemesEngine.labels)
        assertEquals(60.seconds, animeThemesEngine.sentAfter.last())
    }

    @Test
    fun a429WaitsAsLongAsRetryAfterSaysAndIsSentAgain() = networkTest {
        val answer = ScriptedAnswer(status = 429, retryAfter = 20.seconds, rateLimitReset = TestStart + 50.seconds)

        assertEquals(20.seconds, resentAfter(answer))
    }

    @Test
    fun a429WithoutRetryAfterWaitsUntilTheReset() = networkTest {
        assertEquals(50.seconds, resentAfter(ScriptedAnswer(status = 429, rateLimitReset = TestStart + 50.seconds)))
    }

    @Test
    fun aResetPastTheYear2200IsInMilliseconds() = networkTest {
        val reset = (TestStart + 50.seconds).toEpochMilliseconds()

        assertEquals(50.seconds, resentAfter(ScriptedAnswer(status = 429, rawRateLimitReset = reset)))
    }

    @Test
    fun theResetIsByTheServersClock() = networkTest {
        // The server's clock is two hours ahead of the device's.
        val answer = ScriptedAnswer(
            status = 429,
            rateLimitReset = Instant.parse("2026-01-15T20:00:50Z"),
            date = "Thu, 15 Jan 2026 20:00:00 GMT",
        )

        assertEquals(50.seconds, resentAfter(answer))
    }

    @Test
    fun a429ThatNamesNoTimeToComeWaitsAMinute() = networkTest {
        assertEquals(60.seconds, resentAfter(ScriptedAnswer(status = 429)))
        animeThemesEngine.enqueue(ScriptedAnswer(status = 429, rateLimitReset = TestStart - 1.hours))
        animeThemesEngine.enqueue(ScriptedAnswer())
        sendToAnimeThemes("again").await()
        assertEquals(120.seconds, animeThemesEngine.sentAfter.last())
    }

    @Test
    fun a429HoldsTheOthersToo() = networkTest {
        animeThemesEngine.enqueue(ScriptedAnswer(status = 429, retryAfter = 20.seconds))
        animeThemesEngine.enqueue(ScriptedAnswer(), times = 2)
        sendToAnimeThemes("locked out")
        scope.runCurrent()

        sendToAnimeThemes("another")
        scope.advanceUntilIdle()

        assertEquals(listOf(0.seconds, 20.seconds, 20.seconds), animeThemesEngine.sentAfter)
    }

    @Test
    fun anyOtherFailureGoesToTheCallerAndHoldsNobody() = networkTest {
        animeThemesEngine.enqueue(ScriptedAnswer(status = 503, retryAfter = 20.seconds))
        animeThemesEngine.enqueue(ScriptedAnswer(status = 500))
        animeThemesEngine.enqueue(ScriptedAnswer(failure = Exception("dropped")))
        animeThemesEngine.enqueue(ScriptedAnswer())

        assertIs<AppError.NotAnswering>(sendToAnimeThemes("down").await().exceptionOrNull())
        assertIs<AppError.Http>(sendToAnimeThemes("broken").await().exceptionOrNull())
        // Its caller hears of it a moment later, should another network be about to take over.
        val dropped = sendToAnimeThemes("dropped")
        scope.runCurrent()
        assertEquals(true, sendToAnimeThemes("back").await().isSuccess)
        assertIs<AppError.Network>(dropped.await().exceptionOrNull())
        assertEquals(List(4) { 0.seconds }, animeThemesEngine.sentAfter)
    }

    /** How long after [answer], a 429, its request is sent again. */
    private suspend fun NetworkTest.resentAfter(answer: ScriptedAnswer): Duration {
        animeThemesEngine.enqueue(answer)
        animeThemesEngine.enqueue(ScriptedAnswer())

        assertEquals(true, sendToAnimeThemes("locked out").await().isSuccess)

        return animeThemesEngine.sentAfter.run { last() - first() }
    }
}
