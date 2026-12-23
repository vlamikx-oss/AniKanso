// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.feature.auth.api.KeyringPrompts
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * Holds a keyring prompt back until the app's window has had the focus. The start reads the keyring before the window is
 * there, and KDE leaves a prompt that opened first behind it, where nobody sees it (ADR-0069).
 */
@SingleIn(AppScope::class)
@Inject
internal class KeyringPromptGate : KeyringPrompts {

    private val focused = CompletableDeferred<Unit>()

    override fun onWindowFocused() {
        focused.complete(Unit)
    }

    /** Waits for the window, but not forever: one that opens behind another app's may never get the focus. */
    suspend fun awaitWindow() {
        withTimeoutOrNull(WINDOW_LIMIT) { focused.await() }
    }

    companion object {
        val WINDOW_LIMIT = 10.seconds
    }
}

/** Tells the one [KeyringPromptGate], which the graph keeps apart: it is `internal`, and this module's own. */
@ContributesBinding(AppScope::class)
@Inject
internal class BoundKeyringPrompts(gate: KeyringPromptGate) : KeyringPrompts by gate
