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
 */
internal class AndroidConnectivity(context: Context) : Connectivity {

    private val manager = context.getSystemService(ConnectivityManager::class.java)

    private val mutableOnline = MutableStateFlow(
        manager.getNetworkCapabilities(manager.activeNetwork).reachesTheInternet(),
    )
    override val online: StateFlow<Boolean> = mutableOnline.asStateFlow()

    init {
        // Never unregistered: there is one for as long as the process lives.
        manager.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    mutableOnline.value = networkCapabilities.reachesTheInternet()
                }

                // Only when no other network took its place.
                override fun onLost(network: Network) {
                    mutableOnline.value = false
                }
            },
        )
    }

    private fun NetworkCapabilities?.reachesTheInternet(): Boolean = this != null &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
