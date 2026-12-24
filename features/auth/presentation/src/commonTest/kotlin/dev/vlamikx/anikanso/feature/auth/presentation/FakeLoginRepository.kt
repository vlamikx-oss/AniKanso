// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.domain.LoginRepository
import dev.vlamikx.anikanso.feature.auth.domain.LoginRequest
import dev.vlamikx.anikanso.feature.auth.domain.OthersPendingEdits
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlinx.coroutines.CompletableDeferred

/** Its logins have the nonces 1, 2 and so on, and its tokens start with "token". A check ends once [answer] does. */
internal class FakeLoginRepository(private val session: FakeSession) : LoginRepository {
    val checked = mutableListOf<String>()
    var answer = CompletableDeferred<Result<Unit>>()

    /** What a login without AniList's page does. */
    var onResume: suspend () -> Unit = {}

    /** What the next login asks about first. */
    var othersPendingEdits: OthersPendingEdits? = null

    /** How many logouts there were. */
    var logouts = 0
        private set
    private var logins = 0

    override fun newRequest() = LoginRequest(CLIENT, state = "${++logins}")

    override fun isToken(text: String): Boolean = text.startsWith("token")

    override suspend fun logIn(token: String, confirm: suspend (OthersPendingEdits) -> Unit): Result<Unit> {
        checked += token
        othersPendingEdits?.let { confirm(it) }
        return answer.await().onSuccess { session.state.value = SessionState.LoggedIn(7) }
            .also { answer = CompletableDeferred() }
    }

    override suspend fun resume() = onResume()

    override suspend fun logOut() {
        logouts++
        session.state.value = SessionState.Guest
    }

    companion object {
        const val CLIENT = "59839"
    }
}
