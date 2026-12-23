// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The Offline sample's Session, which starts with the sample Viewer logged in (ADR-0070). It lives in memory and never
 * opens the session file. It has no token, because the sample sends nothing.
 */
@Inject
internal class SampleSession(sample: SampleData) : ViewerSession {

    override val state: StateFlow<SessionState> = MutableStateFlow(SessionState.LoggedIn(sample.viewer.id))

    override val keptWithoutKeyring: StateFlow<Boolean> = MutableStateFlow(false)

    override suspend fun awaitState(): SessionState = state.value

    override suspend fun current(): String? = null

    override suspend fun reportRefused(token: String) = Unit

    override suspend fun refresh(): String? = null
}
