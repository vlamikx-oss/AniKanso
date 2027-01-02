// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a read without a network gets. The exceptions are the ones OkHttp throws, on both targets. */
@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class NoNetworkTest {

    @Test
    fun `it fails at once, without waiting for a network to come`() = networkTest {
        for (failure in listOf(UnknownHostException(), NoRouteToHostException(), ConnectException())) {
            engine.enqueue(ScriptedAnswer(failure = failure))

            assertTrue(send("read").await().isFailure)
        }

        assertEquals(0, scope.currentTime)
    }
}
