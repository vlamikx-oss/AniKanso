// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.domain.LoginRepository
import dev.vlamikx.anikanso.feature.auth.domain.LoginRequest
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlinx.coroutines.CompletableDeferred

/** Its logins have the nonces 1, 2 and so on, and its tokens start with "token". A check ends once [answer] does. */
internal class FakeLoginRepository(private val session: FakeSession) : LoginRepository {
    val checked = mutableListOf<String>()
    var answer = CompletableDeferred<Result<Unit>>()

    /** What another try of the keyring does. */
    var onRetryKeyring: suspend () -> Unit = {}
    private var logins = 0

    override fun newRequest() = LoginRequest(CLIENT, state = "${++logins}")

    override fun isToken(text: String): Boolean = text.startsWith("token")

    override suspend fun logIn(token: String): Result<Unit> {
        checked += token
        return answer.await().onSuccess { session.state.value = SessionState.LoggedIn(7) }
            .also { answer = CompletableDeferred() }
    }

    override suspend fun retryKeyring() = onRetryKeyring()

    companion object {
        const val CLIENT = "59839"
    }
}
