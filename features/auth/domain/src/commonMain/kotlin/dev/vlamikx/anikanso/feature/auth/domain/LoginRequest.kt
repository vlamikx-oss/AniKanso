// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

/**
 * One login on AniList's page, by the implicit grant (ADR-0069). [clientId] is this build's AniList client. [state] is a
 * nonce that AniList puts in its answer, so that nobody else's answer is taken for this one's.
 */
class LoginRequest(clientId: String, private val state: String) {

    /** The page where the Viewer approves AniKanso. */
    val url: String =
        "https://anilist.co/api/v2/oauth/authorize?client_id=$clientId&response_type=token&state=$state"

    /** What [redirect], the address AniList's page led to, says about this login. */
    fun answerIn(redirect: String): LoginAnswer {
        // The parameters are after a `#`, and those of a refusal may be after a `?` too. None of the ones read here has
        // characters to unescape.
        val parameters = redirect.split('?', '#', '&').drop(1).associate {
            it.substringBefore('=') to it.substringAfter('=', missingDelimiterValue = "")
        }
        val token = parameters["access_token"]
        return when {
            parameters["state"] != state -> LoginAnswer.Invalid
            !token.isNullOrEmpty() -> LoginAnswer.Approved(token)
            parameters["error"] == "access_denied" -> LoginAnswer.Denied
            else -> LoginAnswer.Invalid
        }
    }
}

/** How a login on AniList's page ended. */
sealed interface LoginAnswer {

    /** The Viewer approved AniKanso, and AniList gave out [token]. */
    class Approved(val token: String) : LoginAnswer

    /** The Viewer said no. */
    data object Denied : LoginAnswer

    /** It isn't an answer to this login. */
    data object Invalid : LoginAnswer
}
