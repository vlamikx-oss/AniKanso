// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/**
 * On the desktop the app posts over the session bus. With none, and in the Offline sample, it posts nothing (ADR-0071).
 */
@ContributesTo(AppScope::class)
@BindingContainer
object PlatformNotifierBindings {

    /** One, because it knows what it has posted. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideSystemNotifier(instance: RunningInstance?, dispatchers: DispatcherProvider): SystemNotifier =
        if (instance == null) SilentNotifier else DesktopNotifier(instance.bus, dispatchers, instance::open)
}
