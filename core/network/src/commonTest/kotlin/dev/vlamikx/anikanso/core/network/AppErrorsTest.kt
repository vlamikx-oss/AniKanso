// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.exception.ApolloNetworkException
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** What a caller gets for each answer AniList can give (ADR-0073). */
class AppErrorsTest {

    @Test
    fun a400WithInvalidTokenIsARefusedToken() = networkTest {
        assertIs<AppError.TokenRefused>(failureOf(ScriptedAnswer.InvalidToken))
    }

    @Test
    fun a400ForAnIdThatIsGoneIsAnInvalidId() = networkTest {
        val answer = validation(""""id":["The selected id is invalid."]""")

        assertIs<AppError.Validation.InvalidId>(failureOf(answer))
    }

    @Test
    fun a400ForAnythingElseGivesAniListsMessages() = networkTest {
        val answer = validation(
            """"score":["The score must be a number."],"id":["The id must be an integer."]""",
        )

        val failure = assertIs<AppError.Validation.Other>(failureOf(answer))

        assertEquals(listOf("The score must be a number.", "The id must be an integer."), failure.messages)
    }

    @Test
    fun a400WithoutAValidationIsAnHttpError() = networkTest {
        val answer = ScriptedAnswer(status = 400, body = errors("Syntax Error: Unexpected }"))

        assertEquals(400, assertIs<AppError.Http>(failureOf(answer)).code)
    }

    @Test
    fun a401IsARequestThatLacksAToken() = networkTest {
        val answer = ScriptedAnswer(status = 401, body = errors("Unauthorized."))

        assertIs<AppError.Unauthorized>(failureOf(answer))
    }

    @Test
    fun a403SayingTheApiIsDisabledMeansAniListIsNotAnswering() = networkTest {
        val message = "The AniList API has been temporarily disabled due to severe stability issues."

        assertIs<AppError.NotAnswering>(failureOf(ScriptedAnswer(status = 403, body = errors(message))))
    }

    @Test
    fun anyOther403IsAnHttpError() = networkTest {
        val answer = ScriptedAnswer(status = 403, body = "<html>Blocked by a proxy</html>")

        assertEquals(403, assertIs<AppError.Http>(failureOf(answer)).code)
    }

    @Test
    fun aGatewayErrorMeansAniListIsNotAnswering() = networkTest {
        for (status in listOf(502, 503, 504, 524)) {
            assertIs<AppError.NotAnswering>(
                failureOf(ScriptedAnswer(status = status, body = "<html></html>")),
                "$status",
            )
        }
    }

    @Test
    fun a404IsNotFound() = networkTest {
        assertIs<AppError.NotFound>(failureOf(ScriptedAnswer(status = 404, body = errors("Not Found."))))
    }

    @Test
    fun a500IsAnHttpError() = networkTest {
        assertEquals(500, assertIs<AppError.Http>(failureOf(ScriptedAnswer(status = 500))).code)
    }

    @Test
    fun a200WithErrorsIsAGraphQlError() = networkTest {
        val failure = assertIs<AppError.GraphQl>(failureOf(ScriptedAnswer(body = errors("Too deep."))))

        assertEquals(listOf("Too deep."), failure.errors)
    }

    @Test
    fun noAnswerIsANetworkError() {
        assertIs<AppError.Network>(ApolloNetworkException("timeout").toAppError())
    }

    private suspend fun NetworkTest.failureOf(answer: ScriptedAnswer): Throwable? {
        engine.enqueue(answer)
        return send("${engine.requests.size}").await().exceptionOrNull()
    }

    private fun errors(message: String) = """{"errors":[{"message":"$message"}],"data":null}"""

    private fun validation(messages: String) = ScriptedAnswer(
        status = 400,
        body = """{"errors":[{"message":"validation","status":400,"validation":{$messages}}],"data":null}""",
    )
}
