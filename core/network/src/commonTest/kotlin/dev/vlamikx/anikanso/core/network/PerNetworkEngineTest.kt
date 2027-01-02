// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.http.HttpMethod
import com.apollographql.apollo.api.http.HttpRequest
import com.apollographql.apollo.api.http.HttpResponse
import com.apollographql.apollo.network.http.HttpEngine
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** A connection opened on a network that is gone is never used again. */
class PerNetworkEngineTest {

    private val network = FakeNetworkChanges()
    private val made = mutableListOf<FakeEngine>()
    private val engine = PerNetworkEngine(network) { FakeEngine().also { made += it } }

    @Test
    fun requestsOnOneNetworkShareAnEngine() = runTest {
        repeat(2) { engine.execute(Request) }

        assertEquals(listOf(2), made.map { it.requests })
    }

    @Test
    fun anotherNetworkGetsAnEngineOfItsOwnAndTheOldOneIsClosed() = runTest {
        engine.execute(Request)

        network.change()
        engine.execute(Request)

        assertEquals(listOf(1, 1), made.map { it.requests })
        assertEquals(listOf(true, false), made.map { it.isClosed })
    }

    private class FakeEngine : HttpEngine {
        var requests = 0
        var isClosed = false

        override suspend fun execute(request: HttpRequest): HttpResponse {
            requests++
            return HttpResponse.Builder(200).build()
        }

        override fun close() {
            isClosed = true
        }
    }

    private companion object {
        val Request = HttpRequest.Builder(HttpMethod.Get, "https://example.com").build()
    }
}
