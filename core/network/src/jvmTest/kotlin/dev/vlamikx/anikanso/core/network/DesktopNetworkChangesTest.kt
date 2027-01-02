// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** How the desktop tells that it is on another network (ADR-0071). */
@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class DesktopNetworkChangesTest {

    private var address: String? = "192.168.1.5"
    private val network = DesktopNetworkChanges { address }

    @Test
    fun `another address is another network`() {
        val before = network.count()
        assertEquals(before, network.count())

        address = "10.0.0.5"

        assertEquals(before + 1, network.count())
        assertEquals(before + 1, network.count())
    }

    @Test
    fun `losing the network is no change until one is back, even with the same address`() {
        val before = network.count()

        address = null
        assertEquals(before, network.count())
        address = "192.168.1.5"

        assertEquals(before + 1, network.count())
    }

    @Test
    fun `the first network after a start without one is a change`() {
        address = null
        val before = network.count()

        address = "192.168.1.5"

        assertEquals(before + 1, network.count())
    }

    @Test
    fun `a request that waits learns of the change within a second`() = runTest {
        val seen = network.count()
        val waiting = launch { network.awaitOtherThan(seen) }
        advanceTimeBy(10.minutes)
        assertFalse(waiting.isCompleted)

        address = "10.0.0.5"
        advanceTimeBy(1.seconds)
        runCurrent()

        assertTrue(waiting.isCompleted)
    }
}
