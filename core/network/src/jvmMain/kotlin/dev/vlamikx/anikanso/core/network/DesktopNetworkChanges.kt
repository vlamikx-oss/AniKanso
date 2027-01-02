// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import kotlinx.coroutines.delay
import java.io.IOException
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.time.Duration.Companion.seconds

/**
 * Takes the address the computer would send from for its network, because the desktop doesn't say when that changes. It
 * only looks when asked: as a request is sent, and every [LookEvery] while a query waits for its answer. So it misses a
 * network that went and came back with the same address in between.
 */
internal class DesktopNetworkChanges(private val localAddress: () -> String?) : NetworkChanges {

    private var last: String? = null
    private var isGone = false
    private var changes = 0

    @Synchronized
    override fun count(): Int {
        val address = localAddress()
        if (address == null) {
            isGone = true
        } else {
            if (isGone || (last != null && address != last)) changes++
            last = address
            isGone = false
        }
        return changes
    }

    override suspend fun awaitOtherThan(seen: Int) {
        while (count() == seen) delay(LookEvery)
    }

    override fun isThere(): Boolean = localAddress() != null
}

/** The address of this computer that leads to the internet, or null without a network. Nothing is sent to find it out. */
internal fun addressToTheInternet(): String? = Documentation.firstNotNullOfOrNull { remote ->
    try {
        DatagramSocket().use { socket ->
            // Connecting a datagram socket only looks the route up.
            socket.connect(InetSocketAddress(InetAddress.getByName(remote), ANY_PORT))
            socket.localAddress.takeUnless { it.isAnyLocalAddress || it.isLoopbackAddress }?.hostAddress
        }
    } catch (_: IOException) {
        null // No route.
    }
}

/** Addresses nobody has (RFC 5737, RFC 3849), so that only the default route leads to them. */
private val Documentation = listOf("192.0.2.1", "2001:db8::1")
private const val ANY_PORT = 443
private val LookEvery = 1.seconds
