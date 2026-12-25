// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The Offline sample's Session, which starts with the sample Viewer logged in (ADR-0070). It lives in memory and never
 * opens the session file. It has no token, because the sample sends nothing, so a login needs none either: [resume] is
 * one already.
 */
@Inject
internal class SampleSession(private val sample: SampleData) : ViewerSession {

    override val state = MutableStateFlow<SessionState>(SessionState.LoggedIn(sample.viewer.id))

    override val keptWithoutKeyring: StateFlow<Boolean> = MutableStateFlow(false)

    override suspend fun awaitState(): SessionState = state.value

    override suspend fun resume() {
        state.value = SessionState.LoggedIn(sample.viewer.id)
    }

    override suspend fun unlockKeyring(): Result<Unit> = Result.success(Unit)

    override suspend fun logIn(new: ViewerToken, prepare: suspend () -> Unit): Result<Unit> {
        prepare()
        return Result.success(resume())
    }

    override suspend fun becomeGuest() {
        state.value = SessionState.Guest
    }

    override suspend fun deleteLogin(): Result<Unit> = Result.success(Unit)

    override suspend fun current(): String? = null

    override suspend fun reportRefused(token: String) = Unit

    override suspend fun refresh(): String? = null
}
