// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.testing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours

class ViewModelTestingTest {

    /** Else it would go on during the next test, on the platform's main thread. */
    @Test
    fun whatAViewModelStillDoesEndsWithItsTest() {
        val steps = mutableListOf<String>()

        runViewModelTest {
            CoroutineScope(Dispatchers.Main + Job()).launch {
                steps += "started"
                delay(1.hours)
                steps += "went on"
            }
        }

        assertEquals(listOf("started", "went on"), steps)
    }
}
