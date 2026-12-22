// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock

/**
 * Gives the dependency graph the Offline sample's one [SampleData], so that every Feature sees the same titles and
 * times (ADR-0070). Only a sample remote data source asks for it, so the live app never makes it.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object SampleBindings {

    @Provides
    @SingleIn(AppScope::class)
    fun provideSampleData(clock: Clock, timeZone: TimeZoneProvider): SampleData = SampleData(clock.now(), timeZone())
}
