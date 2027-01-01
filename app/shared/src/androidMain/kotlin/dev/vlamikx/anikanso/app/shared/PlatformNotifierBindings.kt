// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Context
import coil3.SingletonImageLoader
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.modules.SerializersModule

/** On Android the app posts through the system, and the Offline sample posts nothing (ADR-0070). */
@ContributesTo(AppScope::class)
@BindingContainer
object PlatformNotifierBindings {

    @Provides
    @SingleIn(AppScope::class)
    fun provideAndroidNotifier(
        app: AndroidApp,
        navKeySerializers: Set<SerializersModule>,
        settings: DeviceSettings,
        imageLoaderFactory: SingletonImageLoader.Factory,
    ): AndroidNotifier = AndroidNotifier(app, navKeySerializers, settings) {
        // The screens' own, with its one cache on the disk. No screen may have asked for it yet.
        SingletonImageLoader.setSafe(imageLoaderFactory)
        SingletonImageLoader.get(app.context)
    }

    @Provides
    fun provideSystemNotifier(buildInfo: BuildInfo, android: () -> AndroidNotifier): SystemNotifier =
        if (buildInfo.offlineSample) SilentNotifier else android()

    @Provides
    fun provideContext(app: AndroidApp): Context = app.context
}
