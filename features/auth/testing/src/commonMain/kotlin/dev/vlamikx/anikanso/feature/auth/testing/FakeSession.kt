// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.testing

import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.api.Session
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Duration

/**
 * A Session that a test changes by setting [state]. With [readAfter] it says Guest at first, as the app's does until
 * the session file is read, and the first [awaitState] takes that long to find [stored].
 */
class FakeSession(
    private val stored: SessionState = SessionState.Guest,
    private val readAfter: Duration = Duration.ZERO,
) : Session {

    private var read = readAfter == Duration.ZERO

    override val state = MutableStateFlow(if (read) stored else SessionState.Guest)

    override val keptWithoutKeyring = MutableStateFlow(false)

    override suspend fun awaitState(): SessionState {
        if (!read) {
            delay(readAfter)
            read = true
            state.value = stored
        }
        return state.value
    }
}
