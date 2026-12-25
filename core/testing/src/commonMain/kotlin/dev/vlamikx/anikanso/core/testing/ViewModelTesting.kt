// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.testing

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.turbineScope
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/**
 * Runs a ViewModel test. Inside [testBody] the main dispatcher belongs to the test, so nothing a ViewModel launches
 * runs until the test suspends. That makes the order of its states the same on every run.
 *
 * ```
 * @Test
 * fun showsTheLibrary() = runViewModelTest {
 *     val viewModel = LibraryViewModel(FakeLibraryRepository())
 *
 *     viewModel.test {
 *         assertEquals(loading, awaitState())
 *         assertEquals(content, awaitState())
 *     }
 * }
 * ```
 */
// Replacing the main dispatcher is how every coroutine test of a ViewModel works. The API has been experimental
// since kotlinx-coroutines 1.6 and is kept inside this module.
@OptIn(ExperimentalCoroutinesApi::class)
fun runViewModelTest(testBody: suspend TestScope.() -> Unit): TestResult {
    // Around `runTest`, not inside it: after the body, `runTest` still runs what the ViewModels have left to do. With the
    // main dispatcher already put back, that work would go on in the platform's main thread, during the next test.
    Dispatchers.setMain(StandardTestDispatcher())
    try {
        // It takes its scheduler from the main dispatcher.
        return runTest(testBody = testBody)
    } finally {
        Dispatchers.resetMain()
    }
}

/**
 * Collects the ViewModel's states and side effects, one Turbine each, and runs [validate] against them.
 *
 * The test must consume everything the ViewModel produced: it fails if a state or a side effect is left over when
 * [validate] returns. Call it inside [runViewModelTest].
 */
suspend fun <State : Any, SideEffect : Any> ContractViewModel<State, *, SideEffect>.test(
    validate: suspend ContractViewModelTurbine<State, SideEffect>.() -> Unit,
) {
    turbineScope {
        val states = state.testIn(this, name = "states")
        val sideEffects = sideEffects.testIn(this, name = "side effects")

        ContractViewModelTurbine(states, sideEffects).validate()

        states.cancel()
        sideEffects.cancel()
        states.ensureAllEventsConsumed()
        sideEffects.ensureAllEventsConsumed()
    }
}

/** What a ViewModel test awaits. See [test]. */
class ContractViewModelTurbine<State : Any, SideEffect : Any> internal constructor(
    private val states: ReceiveTurbine<State>,
    private val sideEffects: ReceiveTurbine<SideEffect>,
) {
    /** The next state. The first one is the state the ViewModel had when [test] was called. */
    suspend fun awaitState(): State = states.awaitItem()

    /** The next side effect. */
    suspend fun awaitSideEffect(): SideEffect = sideEffects.awaitItem()
}
