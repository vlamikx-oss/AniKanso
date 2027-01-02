// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.http.HttpRequest
import com.apollographql.apollo.api.http.HttpResponse
import com.apollographql.apollo.network.http.HttpEngine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration

/**
 * Sends each request with an engine of the network it goes out on. An engine keeps its connections open for the next
 * request, and one that was opened on a network that is gone looks open but never answers.
 */
internal class PerNetworkEngine(private val network: NetworkChanges, private val create: () -> HttpEngine) :
    HttpEngine {

    /** Guards the two below. */
    private val mutex = Mutex()
    private var engine: HttpEngine? = null
    private var madeAt = 0

    override suspend fun execute(request: HttpRequest): HttpResponse = current().execute(request)

    private suspend fun current(): HttpEngine = mutex.withLock {
        val count = network.count()
        engine?.takeIf { madeAt == count } ?: create().also {
            engine?.close()
            engine = it
            madeAt = count
        }
    }
}

/**
 * Apollo's default engine with connections of its own, which closing it lets go of. Requests in flight go on. The ones
 * that `DefaultHttpEngine(timeoutMillis)` makes all share their connections. Both targets use OkHttp (ADR-0031).
 */
internal expect fun httpEngineWithOwnConnections(timeout: Duration): HttpEngine
