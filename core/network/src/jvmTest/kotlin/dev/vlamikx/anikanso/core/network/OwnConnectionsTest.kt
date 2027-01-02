// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.http.HttpMethod
import com.apollographql.apollo.api.http.HttpRequest
import com.apollographql.apollo.network.http.HttpEngine
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** Which requests share a connection, told apart on a real server by the port they come from. */
class OwnConnectionsTest {

    private val ports = mutableListOf<Int>()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { exchange ->
            ports += exchange.remoteAddress.port
            exchange.sendResponseHeaders(200, 2)
            exchange.responseBody.use { it.write("{}".encodeToByteArray()) }
        }
        start()
    }

    @AfterTest
    fun stop() = server.stop(0)

    @Test
    fun `an engine uses its connection again, and another one has its own`() = runTest {
        val first = httpEngineWithOwnConnections(5.seconds)
        repeat(2) { first.get() }
        httpEngineWithOwnConnections(5.seconds).get()

        assertEquals(listOf(0, 0, 1), ports.map(ports.distinct()::indexOf))
    }

    @Test
    fun `closing an engine lets go of its connection`() = runTest {
        val engine = httpEngineWithOwnConnections(5.seconds)
        engine.get()

        engine.close()
        engine.get()

        assertEquals(2, ports.distinct().size)
    }

    private suspend fun HttpEngine.get() {
        val url = "http://${server.address.hostString}:${server.address.port}/"
        execute(HttpRequest.Builder(HttpMethod.Get, url).build()).body!!.readByteArray()
    }
}
