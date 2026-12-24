// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LifecycleStartEffect

/**
 * Tells when the screen comes into view and when it goes out of it, to another screen or with the app. Turning or folding
 * the device builds the screen anew, so it is [onShown] again, but nobody left it.
 */
@Composable
fun VisitEffect(onShown: () -> Unit, onLeft: () -> Unit) {
    val currentOnShown by rememberUpdatedState(onShown)
    val currentOnLeft by rememberUpdatedState(onLeft)
    val isRebuilt = screenIsRebuilt()
    LifecycleStartEffect(isRebuilt) {
        currentOnShown()
        onStopOrDispose { if (!isRebuilt()) currentOnLeft() }
    }
}

/** Asks whether the platform stops the screen only to build it anew. */
@Composable
internal expect fun screenIsRebuilt(): () -> Boolean
