// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.api

import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/** The settings. Deep link: `/settings`. */
@Serializable
@SerialName("settings")
data object SettingsKey : NavKey

/** The licences of AniKanso and of every library it ships. Deep link: `/licences`. */
@Serializable
@SerialName("licences")
data object LicencesKey : NavKey

/** Registers this Feature's keys. A key that is missing here crashes the desktop app when it's opened. */
@ContributesTo(AppScope::class)
@BindingContainer
object SettingsNavKeySerializers {
    @Provides
    @IntoSet
    fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(SettingsKey::class, SettingsKey.serializer())
            subclass(LicencesKey::class, LicencesKey.serializer())
        }
    }
}
