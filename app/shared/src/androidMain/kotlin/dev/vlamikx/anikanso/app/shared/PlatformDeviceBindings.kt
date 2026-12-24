// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.os.Build
import dev.vlamikx.anikanso.feature.settings.domain.DeviceInfo
import dev.vlamikx.anikanso.feature.settings.domain.ReportedDevice
import dev.vlamikx.anikanso.feature.settings.domain.ReportedPlatform
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/** On Android the system says what a bug report needs. */
@ContributesTo(AppScope::class)
@BindingContainer
object PlatformDeviceBindings {

    @Provides
    fun provideDeviceInfo(): DeviceInfo = DeviceInfo {
        ReportedDevice(
            platform = ReportedPlatform.Android,
            description = androidDevice(Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE),
        )
    }
}

internal fun androidDevice(manufacturer: String, model: String, release: String): String =
    "$manufacturer $model, Android $release"
