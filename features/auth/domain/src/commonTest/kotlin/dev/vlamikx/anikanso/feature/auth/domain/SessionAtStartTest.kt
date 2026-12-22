// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

import dev.vlamikx.anikanso.core.model.SessionState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class SessionAtStartTest {

    private val now = Instant.parse("2026-01-15T18:00:00Z")

    private class Case(val name: String, val token: ViewerToken?, val storedViewerId: Int?, val session: SessionState)

    @Test
    fun theTokenDecidesAndThenTheStoredViewer() {
        val ahead = ViewerToken("ahead", viewerId = 7, expiresAt = now + 1.seconds)
        val justExpired = ViewerToken("expired", viewerId = 7, expiresAt = now)
        val cases = listOf(
            Case("a token that is still good", ahead, null, SessionState.LoggedIn(7)),
            Case("a token that is still good, and its Viewer's data", ahead, 7, SessionState.LoggedIn(7)),
            Case("an expired token", justExpired, null, SessionState.Lapsed(7)),
            Case("an expired token, and its Viewer's data", justExpired, 7, SessionState.Lapsed(7)),
            Case("no token, but a Viewer's data", null, 7, SessionState.Lapsed(7)),
            Case("nothing", null, null, SessionState.Guest),
        )

        for (case in cases) assertEquals(case.session, sessionAtStart(case.token, case.storedViewerId, now), case.name)
    }

    @Test
    fun aTokenInALogLineDoesNotShowItsValue() {
        assertFalse("secret" in ViewerToken("secret", viewerId = 7, expiresAt = now).toString())
    }
}
