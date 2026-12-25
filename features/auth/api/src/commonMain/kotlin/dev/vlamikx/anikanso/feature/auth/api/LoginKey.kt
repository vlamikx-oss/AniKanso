// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.api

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

/**
 * The login, which every "Log in" opens. It closes itself once someone is logged in, so they are back where they
 * started. Deep link: `/login`.
 */
@Serializable
@SerialName("login")
data object LoginKey : NavKey

/**
 * The question whether to log out, a dialog over the screen it was opened from. It closes itself for a Guest. A logout
 * leads to Home. Deep link: `/logout`.
 */
@Serializable
@SerialName("logout")
data object LogOutKey : NavKey

/** Registers this Feature's keys. A key that is missing here crashes the desktop app when it's opened. */
@ContributesTo(AppScope::class)
@BindingContainer
object AuthNavKeySerializers {
    @Provides
    @IntoSet
    fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(LoginKey::class, LoginKey.serializer())
            subclass(LogOutKey::class, LogOutKey.serializer())
        }
    }
}
