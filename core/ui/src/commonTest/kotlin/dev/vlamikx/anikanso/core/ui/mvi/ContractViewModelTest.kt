// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.mvi

import app.cash.turbine.Event
import app.cash.turbine.test
import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.platformLogWriter
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContractViewModelTest {

    @Test
    fun anEventUpdatesTheState() {
        val viewModel = CounterViewModel()

        viewModel.onEvent(CounterEvent.Increment)
        viewModel.onEvent(CounterEvent.Increment)

        assertEquals(CounterState(count = 2), viewModel.state.value)
    }

    @Test
    fun aSideEffectSentWhileNobodyCollectsIsDeliveredOnceToTheNextCollector() = runTest {
        val viewModel = CounterViewModel()
        viewModel.onEvent(CounterEvent.Increment)
        viewModel.onEvent(CounterEvent.Announce)

        viewModel.sideEffects.test {
            assertEquals(CounterSideEffect.Announced(count = 1), awaitItem())
            expectNoEvents()
        }
        viewModel.sideEffects.test {
            expectNoEvents()
        }
    }

    @Test
    fun aSideEffectThatDoesNotFitTheBufferIsDroppedAndLoggedAsAnError() = runTest {
        val loggedErrors = mutableListOf<String>()
        Logger.setLogWriters(
            object : LogWriter() {
                override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
                    if (severity == Severity.Error) loggedErrors += message
                }
            },
        )
        val viewModel = CounterViewModel()
        val sent = (1..FLOOD_SIZE).map { count ->
            viewModel.onEvent(CounterEvent.Increment)
            viewModel.onEvent(CounterEvent.Announce)
            CounterSideEffect.Announced(count)
        }

        viewModel.sideEffects.test {
            val delivered = cancelAndConsumeRemainingEvents().map { (it as Event.Item).value }

            assertTrue(
                delivered.size in 1 until FLOOD_SIZE,
                "Expected only a part of the flood, got ${delivered.size}.",
            )
            assertEquals(sent.take(delivered.size), delivered)
            assertEquals(FLOOD_SIZE - delivered.size, loggedErrors.size)
        }
    }

    @AfterTest
    fun restoreLogWriters() {
        Logger.setLogWriters(platformLogWriter())
    }
}

/** Far more side effects than any buffer holds. */
private const val FLOOD_SIZE = 1_000

private data class CounterState(val count: Int = 0)

private sealed interface CounterEvent {
    data object Increment : CounterEvent
    data object Announce : CounterEvent
}

private sealed interface CounterSideEffect {
    data class Announced(val count: Int) : CounterSideEffect
}

private class CounterViewModel : ContractViewModel<CounterState, CounterEvent, CounterSideEffect>(CounterState()) {

    override fun processEvent(event: CounterEvent) {
        when (event) {
            CounterEvent.Increment -> updateState { copy(count = count + 1) }
            CounterEvent.Announce -> emitSideEffect(CounterSideEffect.Announced(currentState.count))
        }
    }
}
