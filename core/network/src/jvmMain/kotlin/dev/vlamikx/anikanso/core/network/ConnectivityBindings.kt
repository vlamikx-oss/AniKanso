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

/** Gives the dependency graph the desktop's [Connectivity], which the requests of the Apollo client report to. */
@ContributesTo(AppScope::class)
@BindingContainer
object ConnectivityBindings {

    @Provides
    @SingleIn(AppScope::class)
    fun provideDesktopConnectivity(dispatchers: DispatcherProvider): DesktopConnectivity =
        DesktopConnectivity(TcpConnector(dispatchers), dispatchers)

    @Provides
    fun provideConnectivity(buildInfo: BuildInfo, live: () -> DesktopConnectivity): Connectivity =
        if (buildInfo.offlineSample) AlwaysOnline else live()

    @Provides
    fun provideConnectionReports(live: DesktopConnectivity): ConnectionReports = live
}
