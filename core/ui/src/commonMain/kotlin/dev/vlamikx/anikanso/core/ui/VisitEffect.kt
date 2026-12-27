// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LifecycleStartEffect

/**
 * Tells when the screen comes into view and when it goes out of it, to another screen or with the app. Turning or folding
 * the device builds the screen anew, so [onShow] is called again, but not [onLeave].
 */
@Composable
fun VisitEffect(onShow: () -> Unit, onLeave: () -> Unit) {
    val currentOnShow by rememberUpdatedState(onShow)
    val currentOnLeave by rememberUpdatedState(onLeave)
    val isRebuilt = screenIsRebuilt()
    LifecycleStartEffect(isRebuilt) {
        currentOnShow()
        onStopOrDispose { if (!isRebuilt()) currentOnLeave() }
    }
}

/** Asks whether the platform stops the screen only to build it anew. */
@Composable
internal expect fun screenIsRebuilt(): () -> Boolean
