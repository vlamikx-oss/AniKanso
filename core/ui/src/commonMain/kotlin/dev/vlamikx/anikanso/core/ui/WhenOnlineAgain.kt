// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Whether there is a network, as `Connectivity` has it. The Composition root provides it, so no screen has to know about
 * it. Without it, as in a preview, there always is one.
 */
val LocalOnline = staticCompositionLocalOf<Flow<Boolean>> { flowOf(true) }

/**
 * Runs [action] once when the network returns. That it was gone is saved, so if it returns while the caller is scrolled
 * away or under another screen, [action] runs when the caller is back. Nothing runs while the network was there all along:
 * what fails then would fail again and again. [LoadFailureMessage] has it already. It is for a failure shown in other words.
 */
@Composable
fun WhenOnlineAgain(action: () -> Unit) {
    val online = LocalOnline.current
    val currentAction by rememberUpdatedState(action)
    var wasOffline by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(online) {
        online.collect { isOnline ->
            val returned = isOnline && wasOffline
            wasOffline = !isOnline
            if (returned) currentAction()
        }
    }
}
