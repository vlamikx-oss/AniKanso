// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import java.net.ConnectException
import java.net.InetAddress
import java.net.NoRouteToHostException
import java.net.ServerSocket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** How the desktop tells whether there is a network (ADR-0071), under the real client. */
@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class DesktopConnectivityTest {

    @Test
    fun `it is online until a request fails for lack of network`() = runTest {
        for (failure in listOf(UnknownHostException(), NoRouteToHostException(), ConnectException())) {
            with(Setup(this)) {
                assertTrue(online)

                fail(failure)

                assertFalse(online, "$failure")
            }
        }
    }

    @Test
    fun `an AnimeThemes request that fails for lack of network counts too`() = desktopTest(ANIME_THEMES) {
        fail(UnknownHostException())

        assertFalse(online)
    }

    @Test
    fun `a timeout means no network only when AniList can't be connected to`() = desktopTest {
        connector.reachable = true
        fail(SocketTimeoutException())
        delay(1.seconds)
        assertTrue(online, "AniList is slow")

        connector.reachable = false
        fail(SocketTimeoutException())
        delay(1.seconds)
        assertFalse(online, "the network drops everything")
    }

    @Test
    fun `a request that fails for another reason changes nothing`() = desktopTest {
        fail(SocketException("Connection reset"))
        delay(1.minutes)

        assertTrue(online)
        assertEquals(emptyList(), connector.tries)
    }

    @Test
    fun `it tries to connect to AniList every 30 seconds until that succeeds, without a request`() = desktopTest {
        fail(UnknownHostException())
        delay(80.seconds)
        assertFalse(online)

        connector.reachable = true
        delay(11.seconds)
        assertTrue(online)

        delay(10.minutes)
        assertEquals(listOf(30.seconds, 60.seconds, 90.seconds), connector.tries)
        assertEquals(1, network.engine.requests.size, "only the request that failed")
    }

    @Test
    fun `a try gives up after 5 seconds and doesn't put off the next one`() = desktopTest {
        connector.answers = false
        fail(UnknownHostException())

        delay(65.seconds)

        assertEquals(listOf(30.seconds, 60.seconds), connector.tries)
        assertFalse(online)
        connector.answers = true
        connector.reachable = true
        delay(26.seconds)
        assertTrue(online)
    }

    @Test
    fun `it never tries while online`() = desktopTest {
        answer(ScriptedAnswer())

        delay(10.minutes)

        assertEquals(emptyList(), connector.tries)
    }

    @Test
    fun `any answer from AniList means it is online again`() = runTest {
        for (status in listOf(200, 404, 500)) {
            with(Setup(this)) {
                fail(UnknownHostException())

                answer(ScriptedAnswer(status = status))

                assertTrue(online, "$status")
                delay(10.minutes)
                assertEquals(emptyList(), connector.tries, "$status")
            }
        }
    }

    @Test
    fun `an answer from another server doesn't mean AniList can be reached`() = desktopTest(ANIME_THEMES) {
        fail(UnknownHostException())

        answer(ScriptedAnswer())

        assertFalse(online)
    }

    @Test
    fun `the Offline sample is always online`() = desktopTest {
        fail(UnknownHostException())

        fun boundWith(offlineSample: Boolean) = ConnectivityBindings.provideConnectivity(
            BuildInfo(
                debug = false,
                offlineSample,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        ) {
            connectivity
        }

        assertFalse(boundWith(offlineSample = false).online.value)
        assertTrue(boundWith(offlineSample = true).online.value)
    }

    @Test
    fun `the real connector tells an open port from a closed one`() = runTest {
        val connector = TcpConnector(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        val loopback = InetAddress.getLoopbackAddress()
        val server = ServerSocket(0, 1, loopback)

        assertTrue(connector.connects(loopback.hostAddress, server.localPort, 5.seconds))

        server.close()
        assertFalse(connector.connects(loopback.hostAddress, server.localPort, 5.seconds))
    }

    private fun desktopTest(url: String = "https://graphql.anilist.co", test: suspend Setup.() -> Unit): TestResult =
        runTest { Setup(this, url).test() }

    private class Setup(scope: TestScope, url: String = "https://graphql.anilist.co") {
        val connector = FakeConnector(scope)
        val connectivity = DesktopConnectivity(connector, scope.backgroundScope)
        val network = NetworkTest(scope, scope.testClock(), url, reports = connectivity)

        val online: Boolean get() = connectivity.online.value

        suspend fun fail(failure: Exception) = answer(ScriptedAnswer(failure = failure))

        suspend fun answer(answer: ScriptedAnswer) {
            network.engine.enqueue(answer)
            network.send("a request").await()
        }
    }

    /** Refuses a connection at once, until it is [reachable]. While it doesn't [answers], a try never ends. */
    private class FakeConnector(private val scope: TestScope) : Connector {
        private val start = scope.currentTime

        var reachable = false
        var answers = true

        /** When each try began, counted from the start. */
        val tries = mutableListOf<Duration>()

        override suspend fun connects(host: String, port: Int, timeout: Duration): Boolean {
            assertEquals("graphql.anilist.co:443", "$host:$port")
            tries += (scope.currentTime - start).milliseconds
            assertEquals(5.seconds, timeout)
            if (!answers) awaitCancellation()
            return reachable
        }
    }

    private companion object {
        const val ANIME_THEMES = "https://graphql.animethemes.moe"
    }
}
