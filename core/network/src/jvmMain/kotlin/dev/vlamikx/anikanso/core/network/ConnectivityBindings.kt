// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.Connectivity
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** Gives the dependency graph the desktop's [Connectivity], which the requests of the Apollo client report to. */
@ContributesTo(AppScope::class)
@BindingContainer
object ConnectivityBindings {

    @Provides
    @SingleIn(AppScope::class)
    fun provideDesktopConnectivity(dispatchers: DispatcherProvider): DesktopConnectivity =
        DesktopConnectivity(TcpConnector(dispatchers), CoroutineScope(SupervisorJob() + dispatchers.default))

    @Provides
    fun provideConnectivity(buildInfo: BuildInfo, live: () -> DesktopConnectivity): Connectivity =
        if (buildInfo.offlineSample) AlwaysOnline else live()

    @Provides
    @SingleIn(AppScope::class)
    fun provideNetworkChanges(buildInfo: BuildInfo): NetworkChanges =
        if (buildInfo.offlineSample) SteadyNetwork else DesktopNetworkChanges(::addressToTheInternet)

    @Provides
    fun provideConnectionReports(live: DesktopConnectivity): ConnectionReports = live
}
