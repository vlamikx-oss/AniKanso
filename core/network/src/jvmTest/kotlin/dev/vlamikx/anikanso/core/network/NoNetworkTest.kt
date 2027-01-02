// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** What a read without a network gets. The exceptions are the ones OkHttp throws, on both targets. */
@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class NoNetworkTest {

    @Test
    fun `it fails at once, without waiting for a network to come`() = networkTest {
        network.isOnline = false
        for (failure in listOf(UnknownHostException(), NoRouteToHostException(), ConnectException())) {
            engine.enqueue(ScriptedAnswer(failure = failure))

            assertTrue(send("read").await().isFailure)
        }

        assertEquals(0, scope.currentTime)
    }

    /** The system still believes in the Wi-Fi that just went, and mobile data takes over a moment later. */
    @Test
    fun `it is sent again when a network takes over that wasn't announced yet`() = networkTest {
        engine.enqueue(ScriptedAnswer(failure = UnknownHostException()))
        engine.enqueue(ScriptedAnswer())
        val read = send("read")

        scope.advanceTimeBy(30.milliseconds)
        network.change()

        assertTrue(read.await().isSuccess)
        assertEquals(listOf(Duration.ZERO, 30.milliseconds), sentAfter)
    }
}
