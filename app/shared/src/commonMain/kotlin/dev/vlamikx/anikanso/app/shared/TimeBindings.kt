// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import kotlinx.datetime.TimeZoneContext
import kotlin.time.Clock

/** Gives the dependency graph the device's clock and time zone. Nothing else reads them (`[AF-ARCH-15]`). */
@ContributesTo(AppScope::class)
@BindingContainer
object TimeBindings {

    @Provides
    fun provideClock(): Clock = Clock.System

    @Provides
    fun provideTimeZoneProvider(): TimeZoneProvider = TimeZoneProvider { TimeZoneContext.System.currentTimeZone() }
}
