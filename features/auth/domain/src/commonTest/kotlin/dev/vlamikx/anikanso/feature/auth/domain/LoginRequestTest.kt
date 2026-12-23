// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class LoginRequestTest {

    private val request = LoginRequest(clientId = "59839", state = "nonce")

    @Test
    fun itOpensAniListsPageForThisBuildsClient() {
        assertEquals(
            "https://anilist.co/api/v2/oauth/authorize?client_id=59839&response_type=token&state=nonce",
            request.url,
        )
    }

    @Test
    fun anApprovalHasTheToken() {
        val redirects = listOf(
            "anikanso://auth#access_token=a.b-c_d.e&token_type=Bearer&expires_in=31536000&state=nonce",
            "anikanso-debug://auth/#state=nonce&access_token=a.b-c_d.e",
        )
        for (redirect in redirects) {
            assertEquals("a.b-c_d.e", assertIs<LoginAnswer.Approved>(request.answerIn(redirect), redirect).token)
        }
    }

    @Test
    fun aRefusalIsNoError() {
        val redirects = listOf(
            "anikanso://auth#error=access_denied&error_description=The+user+denied+it&state=nonce",
            "anikanso://auth?state=nonce#error=access_denied",
        )
        for (redirect in redirects) assertEquals(LoginAnswer.Denied, request.answerIn(redirect), redirect)
    }

    @Test
    fun anythingElseIsNoAnswerToThisLogin() {
        val redirects = listOf(
            "anikanso://auth",
            "anikanso://auth#state=nonce",
            "anikanso://auth#access_token=&state=nonce",
            "anikanso://auth#access_token=a.b.c",
            "anikanso://auth#access_token=a.b.c&state=another",
            "anikanso://auth#error=access_denied&state=another",
            "anikanso://auth#error=server_error&state=nonce",
        )
        for (redirect in redirects) assertEquals(LoginAnswer.Invalid, request.answerIn(redirect), redirect)
    }
}
