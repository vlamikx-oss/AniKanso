// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/** The desktop app posts no notifications yet. */
@ContributesTo(AppScope::class)
@BindingContainer
object PlatformNotifierBindings {

    @Provides
    fun provideSystemNotifier(): SystemNotifier = SilentNotifier
}
