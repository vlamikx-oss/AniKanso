// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import android.content.Context
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.Connectivity
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/** Gives the dependency graph Android's own word on the network, so nothing listens to how the requests go. */
@ContributesTo(AppScope::class)
@BindingContainer
object ConnectivityBindings {

    @Provides
    @SingleIn(AppScope::class)
    fun provideAndroidConnectivity(context: Context): AndroidConnectivity = AndroidConnectivity(context)

    @Provides
    fun provideConnectivity(buildInfo: BuildInfo, live: () -> AndroidConnectivity): Connectivity =
        if (buildInfo.offlineSample) AlwaysOnline else live()

    @Provides
    fun provideNetworkChanges(buildInfo: BuildInfo, live: () -> AndroidConnectivity): NetworkChanges =
        if (buildInfo.offlineSample) SteadyNetwork else live()

    @Provides
    fun provideConnectionReports(): ConnectionReports = IgnoredReports
}
