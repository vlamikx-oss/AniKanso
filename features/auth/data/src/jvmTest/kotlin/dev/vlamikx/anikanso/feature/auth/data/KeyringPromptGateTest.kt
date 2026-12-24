// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class KeyringPromptGateTest {

    private val gate = KeyringPromptGate()

    @Test
    fun aPromptWaitsForTheWindow() = runTest {
        val prompt = launch { gate.awaitWindow() }
        runCurrent()
        assertFalse(prompt.isCompleted)

        gate.onWindowFocused()
        runCurrent()
        assertTrue(prompt.isCompleted)
    }

    @Test
    fun aLaterPromptDoesNotWait() = runTest {
        gate.onWindowFocused()
        gate.awaitWindow()
        assertEquals(0, currentTime)
    }

    @Test
    fun aWindowThatNeverGetsTheFocusHoldsThePromptUpOnlyForAWhile() = runTest {
        gate.awaitWindow()
        assertEquals(KeyringPromptGate.WINDOW_LIMIT.inWholeMilliseconds, currentTime)
    }
}
