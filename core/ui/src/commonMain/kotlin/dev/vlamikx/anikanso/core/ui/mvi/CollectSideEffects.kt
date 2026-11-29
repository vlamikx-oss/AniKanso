// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.mvi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Hands each of a ViewModel's side effects to [onSideEffect] while the screen is at least started.
 *
 * Call it exactly once per ViewModel, in its `XxxRoute`: `viewModel.sideEffects.CollectSideEffects { … }`. A side
 * effect goes to one collector only, so a second call would take some of them away from the first.
 */
@Composable
fun <SideEffect : Any> Flow<SideEffect>.CollectSideEffects(onSideEffect: suspend (SideEffect) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnSideEffect by rememberUpdatedState(onSideEffect)

    LaunchedEffect(this, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // `immediate` handles a side effect in the same dispatch that received it. A second dispatch would
            // leave a gap in which the screen could stop and the side effect would be lost.
            withContext(Dispatchers.Main.immediate) {
                collect { sideEffect -> currentOnSideEffect(sideEffect) }
            }
        }
    }
}
