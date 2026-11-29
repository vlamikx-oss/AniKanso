// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos

/**
 * Runs [action] once, after the window has drawn its first frame. The packaged app's smoke test exits from here
 * (ADR-0049).
 */
@Composable
internal fun AfterFirstFrame(action: () -> Unit) {
    val currentAction by rememberUpdatedState(action)
    LaunchedEffect(Unit) {
        // The first frame is composed, laid out and drawn after this callback. The next frame starts only once it was.
        withFrameNanos { }
        withFrameNanos { }
        currentAction()
    }
}
