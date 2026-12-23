// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.Connectivity
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Works out from the app's own requests whether there is a network, because the desktop doesn't say (ADR-0071). It is
 * offline from the first request that fails for lack of one. From then on it tries to connect to AniList every
 * [TryEvery], which is no request and costs nothing of the rate limit. It is online again once that succeeds, or once
 * AniList answers a request.
 */
class DesktopConnectivity internal constructor(private val connector: Connector, dispatchers: DispatcherProvider) :
    Connectivity,
    ConnectionReports {

    private val mutableOnline = MutableStateFlow(true)
    override val online: StateFlow<Boolean> = mutableOnline.asStateFlow()

    init {
        CoroutineScope(SupervisorJob() + dispatchers.default).launch {
            online.collectLatest { online -> if (!online) tryToConnect() }
        }
    }

    override fun aniListAnswered() {
        mutableOnline.value = true
    }

    override fun noConnection() {
        mutableOnline.value = false
    }

    /** Goes on until it is cancelled, which being online does. */
    private suspend fun tryToConnect() {
        delay(TryEvery)
        while (true) {
            // Ends when both have, so the time a try takes doesn't put off the next one.
            coroutineScope {
                launch { delay(TryEvery) }
                if (connector.connects(ANILIST_HOST, HTTPS_PORT, ConnectTimeout)) mutableOnline.value = true
            }
        }
    }
}

/** Opens a TCP connection and closes it again. */
internal fun interface Connector {
    /** Whether [host] accepted a connection on [port] within [timeout]. */
    suspend fun connects(host: String, port: Int, timeout: Duration): Boolean
}

internal class TcpConnector(private val dispatchers: DispatcherProvider) : Connector {

    override suspend fun connects(host: String, port: Int, timeout: Duration): Boolean = withContext(dispatchers.io) {
        try {
            Socket().use { it.connect(InetSocketAddress(host, port), timeout.inWholeMilliseconds.toInt()) }
            true
        } catch (_: IOException) {
            // Still no network, which is what this finds out.
            false
        }
    }
}

private const val HTTPS_PORT = 443
private val TryEvery = 30.seconds
private val ConnectTimeout = 5.seconds
