// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.api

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
 * The page of the character [id]. Deep link: `/character/{id}`, as on AniList. The serial name is the link's path, so
 * renaming it breaks the links already shared.
 */
@Serializable
@SerialName("character")
data class CharacterKey(val id: Int) : NavKey

/** Registers [CharacterKey]. A key that is missing here crashes the desktop app when it's opened. */
@ContributesTo(AppScope::class)
@BindingContainer
object CharacterNavKeySerializers {
    @Provides
    @IntoSet
    fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(CharacterKey::class, CharacterKey.serializer())
        }
    }
}
