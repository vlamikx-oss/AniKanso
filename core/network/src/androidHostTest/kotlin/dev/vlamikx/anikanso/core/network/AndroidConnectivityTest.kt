// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET
import android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED
import android.os.Build
import dev.vlamikx.anikanso.core.common.BuildInfo
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowNetworkCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What Android says about the default network, and what the app makes of it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.S]) // The app's minSdk.
class AndroidConnectivityTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val network = checkNotNull(manager.activeNetwork)

    @Test
    fun `it starts with what the default network can do`() {
        shadowOf(manager).setNetworkCapabilities(network, capabilities(NET_CAPABILITY_INTERNET))
        assertFalse(AndroidConnectivity(context).online.value)

        shadowOf(manager)
            .setNetworkCapabilities(network, capabilities(NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED))
        assertTrue(AndroidConnectivity(context).online.value)
    }

    @Test
    fun `it is online while the default network reaches the internet`() {
        val connectivity = AndroidConnectivity(context)
        val android = shadowOf(manager).networkCallbacks.single()

        val seen = listOf(
            capabilities(NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED),
            capabilities(NET_CAPABILITY_INTERNET),
            capabilities(NET_CAPABILITY_VALIDATED),
        ).map {
            android.onCapabilitiesChanged(network, it)
            connectivity.online.value
        }
        assertEquals(listOf(true, false, false), seen)

        android.onCapabilitiesChanged(network, capabilities(NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED))
        android.onLost(network)
        assertFalse(connectivity.online.value)
    }

    @Test
    fun `it is offline while Android keeps the app off the network`() {
        val connectivity = AndroidConnectivity(context)
        val android = shadowOf(manager).networkCallbacks.single()
        val working = capabilities(NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED)
        android.onCapabilitiesChanged(network, working)

        android.onBlockedStatusChanged(network, true)
        assertFalse(connectivity.online.value)
        android.onCapabilitiesChanged(network, working)
        assertFalse(connectivity.online.value, "a network that works is of no use to it")

        android.onBlockedStatusChanged(network, false)
        assertTrue(connectivity.online.value)
    }

    @Test
    fun `the Offline sample is always online`() {
        shadowOf(manager).setNetworkCapabilities(network, capabilities())

        val sample = ConnectivityBindings.provideConnectivity(
            BuildInfo(
                debug = true,
                offlineSample = true,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        ) { AndroidConnectivity(context) }

        assertTrue(sample.online.value)
    }

    @Test
    fun `another default network is a change, and the one that was there isn't`() {
        val connectivity = AndroidConnectivity(context)
        val android = shadowOf(manager).networkCallbacks.single()
        val working = capabilities(NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED)
        val atStart = connectivity.count()
        android.onAvailable(network)
        assertEquals(atStart, connectivity.count())
        android.onCapabilitiesChanged(network, working)

        // Wi-Fi takes over from mobile data that still works, so it is never offline.
        val before = connectivity.count()
        val wifi = ShadowNetwork.newInstance(7)
        android.onAvailable(wifi)
        assertTrue(connectivity.count() > before)
        val after = connectivity.count()
        android.onCapabilitiesChanged(wifi, working)
        assertEquals(after, connectivity.count())
    }

    @Test
    fun `the internet coming back on the same network is a change`() {
        val connectivity = AndroidConnectivity(context)
        val android = shadowOf(manager).networkCallbacks.single()
        val working = capabilities(NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED)
        android.onCapabilitiesChanged(network, working)
        val before = connectivity.count()

        android.onCapabilitiesChanged(network, capabilities(NET_CAPABILITY_INTERNET))
        assertEquals(before, connectivity.count(), "nothing to send over yet")
        android.onCapabilitiesChanged(network, working)

        assertEquals(before + 1, connectivity.count())
    }

    private fun capabilities(vararg names: Int): NetworkCapabilities =
        ShadowNetworkCapabilities.newInstance().also { names.forEach(shadowOf(it)::addCapability) }
}
