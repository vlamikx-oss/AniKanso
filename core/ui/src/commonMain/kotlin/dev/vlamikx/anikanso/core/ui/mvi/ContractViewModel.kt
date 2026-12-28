// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.mvi

import androidx.lifecycle.ViewModel
import co.touchlab.kermit.Logger
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.onFailure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.updateAndGet

/**
 * The base of every ViewModel. It speaks one screen's Contract: [State] out, [Event]s in.
 *
 * A subclass starts loading its data in its own `init`.
 */
abstract class ContractViewModel<State : Any, Event : Any, SideEffect : Any>(initialState: State) : ViewModel() {

    protected val logger = Logger.withTag(this::class.simpleName ?: "ContractViewModel")

    val state: StateFlow<State>
        field = MutableStateFlow(initialState)

    protected val currentState: State get() = state.value

    /** Whether the UI is showing the state. A screen that another one covers keeps its ViewModel, but doesn't show it. */
    protected val isShown: Flow<Boolean> = state.subscriptionCount.map { it > 0 }.distinctUntilChanged()

    // A buffered channel keeps a side effect that is sent while the UI isn't collecting (rotation, fold, resize) and
    // delivers it once. `receiveAsFlow()` hands each one to a single collector, so a ViewModel has exactly one.
    private val sideEffectChannel = Channel<SideEffect>(Channel.BUFFERED)
    val sideEffects: Flow<SideEffect> = sideEffectChannel.receiveAsFlow()

    /** The single way in for everything the UI reports. */
    fun onEvent(event: Event) {
        logger.d { "Event: $event" }
        processEvent(event)
    }

    protected abstract fun processEvent(event: Event)

    /** Atomically updates the state. [reducer] must be pure: it may run more than once under contention. */
    protected fun updateState(reducer: State.() -> State) {
        val newState = state.updateAndGet(reducer)
        logger.v { "State: $newState" }
    }

    /**
     * Sends a one-off side effect to the UI. A full buffer drops it: that means a flood of side effects, which is a
     * bug, so it's logged as an error.
     */
    protected fun emitSideEffect(sideEffect: SideEffect) {
        logger.d { "SideEffect: $sideEffect" }
        sideEffectChannel.trySend(sideEffect).onFailure {
            logger.e { "SideEffect dropped, the buffer is full: $sideEffect" }
        }
    }
}
