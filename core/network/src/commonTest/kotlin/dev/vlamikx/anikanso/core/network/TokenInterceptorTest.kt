// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Where the Viewer's token goes and what happens when AniList refuses it (ADR-0073). */
@OptIn(ExperimentalCoroutinesApi::class)
class TokenInterceptorTest {

    @Test
    fun sendsTheTokenToAniList() = networkTest {
        tokens.token = "secret"
        engine.enqueue(ScriptedAnswer())

        send("with a token").await()

        assertEquals("Bearer secret", authorization.single())
    }

    @Test
    fun sendsTheTokenNowhereElse() {
        val others = listOf(
            "https://api.animethemes.moe/graphql",
            "https://graphql.anilist.co.example.com",
            // Anyone on the way could read it.
            "http://graphql.anilist.co",
        )
        others.forEach { url -> sendsNoTokenTo(url) }
    }

    private fun sendsNoTokenTo(url: String) = networkTest(url) {
        tokens.token = "secret"
        engine.enqueue(ScriptedAnswer())

        send("elsewhere").await()

        assertEquals(url, engine.requests.single().url)
        assertEquals(null, authorization.single(), url)
    }

    @Test
    fun sendsTheRequestWithoutATokenWhenThereIsNone() = networkTest {
        engine.enqueue(ScriptedAnswer())

        send("a Guest's").await()

        assertEquals(null, authorization.single())
    }

    @Test
    fun aViewersRequestIsNeverSentWithoutAToken() = networkTest {
        tokens.token = "secret"
        engine.enqueue(ScriptedAnswer())
        assertTrue(sendAsViewer("with a token").await().isSuccess)

        tokens.token = null
        val failure = sendAsViewer("without").await().exceptionOrNull()

        assertIs<AppError.TokenRefused>(failure)
        assertEquals(listOf("with a token"), sentLabels)
        assertEquals(emptyList(), tokens.refused)
    }

    @Test
    fun reportsARefusedTokenAndSendsNeitherTheRequestNorTheTokenAgain() = networkTest {
        tokens.token = "revoked"
        engine.enqueue(ScriptedAnswer.InvalidToken)
        engine.enqueue(ScriptedAnswer())

        val failure = send("refused").await().exceptionOrNull()
        send("next").await()

        assertIs<AppError.TokenRefused>(failure)
        assertEquals(listOf("revoked"), tokens.refused)
        assertEquals(listOf("refused", "next"), sentLabels)
        assertEquals(listOf("Bearer revoked", null), authorization)
    }

    @Test
    fun aCandidateTokenGoesOutInPlaceOfTheStoredOne() = networkTest {
        tokens.token = "stored"
        engine.enqueue(ScriptedAnswer(), times = 2)

        sendWithCandidate("candidate", "a login's check").await()
        send("next").await()

        assertEquals(listOf("Bearer candidate", "Bearer stored"), authorization)
    }

    @Test
    fun aCandidateTokenIsSentToAniListOnly() = networkTest("https://graphql.anilist.co.example.com") {
        engine.enqueue(ScriptedAnswer())

        sendWithCandidate("candidate", "elsewhere").await()

        assertEquals(null, authorization.single())
    }

    @Test
    fun a401DoesNotRefuseTheToken() = networkTest {
        tokens.token = "secret"
        engine.enqueue(ScriptedAnswer(status = 401))

        send("a Viewer's").await()

        assertEquals(emptyList(), tokens.refused)
    }

    @Test
    fun aRequestThatWaitedGetsTheTokenOfTheMomentItIsSent() = networkTest {
        tokens.token = "old"
        engine.enqueue(ScriptedAnswer(status = 429, retryAfter = 30.seconds))
        engine.enqueue(ScriptedAnswer())
        val lockedOut = send("locked out")
        scope.runCurrent()

        tokens.token = "new"
        lockedOut.await()

        assertEquals(listOf("Bearer old", "Bearer new"), authorization)
    }

    private val NetworkTest.authorization: List<String?>
        get() = engine.requests.map { it.header("Authorization") }
}
