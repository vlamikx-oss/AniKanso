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

/**
 * Follows the default network, the one requests go out on. It is online once Android has checked that the internet can
 * be reached through it, so a Wi-Fi with a login page doesn't count.
 *
 * While Android keeps the app itself off the network, as newer versions do in the background, it isn't online either. So
 * coming back to the app is also the network returning, which retries what failed meanwhile.
 */
internal class AndroidConnectivity(context: Context) : Connectivity {

    private val manager = context.getSystemService(ConnectivityManager::class.java)

    // Android calls back on one thread, so nothing else touches these two.
    private var reachesTheInternet = manager.getNetworkCapabilities(manager.activeNetwork).reachesTheInternet()
    private var blocked = false

    private val mutableOnline = MutableStateFlow(reachesTheInternet)
    override val online: StateFlow<Boolean> = mutableOnline.asStateFlow()

    init {
        // Never unregistered: there is one for as long as the process lives.
        manager.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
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

    private fun update() {
        mutableOnline.value = reachesTheInternet && !blocked
    }

    private fun NetworkCapabilities?.reachesTheInternet(): Boolean = this != null &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
