// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.runSuspendCatching
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import kotlinx.coroutines.test.runTest
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * When the client asks for a picture again. A retry that can't succeed only keeps the placeholder on screen for longer.
 * The exceptions are the ones OkHttp throws, on both targets.
 */
class HttpRetryTest {

    private val config = NetworkConfig(
        graphQlUrl = "https://example.com/graphql",
        animeThemesUrl = "https://example.com/themes",
        userAgent = "AniKanso",
        timeout = 30.seconds,
        maxRetries = 2,
        retryDelay = 1.milliseconds,
        logRequests = false,
        offlineSample = false,
    )

    @Test
    fun doesNotRetryWhenTheServersNameCantBeResolved() = runTest {
        // What a device without a connection gets for every request.
        assertEquals(1, requestsUntilFailure(UnknownHostException("example.com")))
    }

    @Test
    fun doesNotRetryWhenThereIsNoRouteToTheServer() = runTest {
        assertEquals(1, requestsUntilFailure(NoRouteToHostException("No route to host")))
    }

    @Test
    fun doesNotRetryWhenTheConnectionCantBeMade() = runTest {
        assertEquals(1, requestsUntilFailure(ConnectException("Network is unreachable")))
    }

    @Test
    fun retriesWhenAnOpenConnectionDrops() = runTest {
        assertEquals(1 + config.maxRetries, requestsUntilFailure(IOException("Connection reset")))
    }

    /** How many times the client sends a request whose every attempt fails with [failure]. */
    private suspend fun requestsUntilFailure(failure: Throwable): Int {
        var requests = 0
        val client = HttpClient(
            MockEngine {
                requests++
                throw failure
            },
        ) { configureFrom(config) }
        runSuspendCatching { client.get("https://example.com/cover.jpg").bodyAsBytes() }
        return requests
    }
}
