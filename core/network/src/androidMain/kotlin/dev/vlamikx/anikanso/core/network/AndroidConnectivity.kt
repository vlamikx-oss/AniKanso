// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dev.vlamikx.anikanso.core.common.Connectivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/**
 * Follows the default network, the one requests go out on. It is online once Android has checked that the internet can
 * be reached through it, so a Wi-Fi with a login page doesn't count.
 *
 * While Android keeps the app itself off the network, as newer versions do in the background, it isn't online either. So
 * coming back to the app is also the network returning, which retries what failed meanwhile.
 */
class AndroidConnectivity internal constructor(context: Context) :
    Connectivity,
    NetworkChanges {

    private val manager = context.getSystemService(ConnectivityManager::class.java)

    // Android calls back on one thread, so nothing else touches these three.
    private var network = manager.activeNetwork
    private var reachesTheInternet = manager.getNetworkCapabilities(network).reachesTheInternet()
    private var blocked = false

    private val mutableOnline = MutableStateFlow(reachesTheInternet)
    override val online: StateFlow<Boolean> = mutableOnline.asStateFlow()

    private val changes = MutableStateFlow(0)

    init {
        // Never unregistered: there is one for as long as the process lives.
        manager.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                // Android tells about the network that was there already, too.
                override fun onAvailable(network: Network) {
                    if (network != this@AndroidConnectivity.network) changes.update { it + 1 }
                    this@AndroidConnectivity.network = network
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    reachesTheInternet = networkCapabilities.reachesTheInternet()
                    update()
                }

                // Only when no other network took its place.
                override fun onLost(network: Network) {
                    reachesTheInternet = false
                    update()
                }

                // Also called for every new default network.
                override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
                    this@AndroidConnectivity.blocked = blocked
                    update()
                }
            },
        )
    }

    override fun count(): Int = changes.value

    override suspend fun awaitOtherThan(seen: Int) {
        changes.first { it != seen }
    }

    override fun isThere(): Boolean = online.value

    private fun update() {
        val isOnline = reachesTheInternet && !blocked
        // What was sent before then may have got lost.
        if (isOnline && !mutableOnline.value) changes.update { it + 1 }
        mutableOnline.value = isOnline
    }

    private fun NetworkCapabilities?.reachesTheInternet(): Boolean = this != null &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
