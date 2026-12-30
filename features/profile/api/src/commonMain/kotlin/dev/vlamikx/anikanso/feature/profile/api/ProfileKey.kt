// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.api

import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.model.MediaType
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
 * The Profile screen. Deep link: `/profile`. The serial name is the link's path, so renaming it
 * breaks the links already shared.
 */
@Serializable
@SerialName("profile")
data object ProfileKey : NavKey

/** The Viewer's Favourites, in tabs. Deep link: `/favourites`. */
@Serializable
@SerialName("favourites")
data object FavouritesKey : NavKey

/**
 * The Stats of the Viewer's anime or manga. Deep link: `/stats/{type}`, with the name of the type, such as
 * `/stats/ANIME`.
 */
@Serializable
@SerialName("stats")
data class StatsKey(val type: MediaType) : NavKey

/** Registers the keys above. A key that is missing here crashes the desktop app when it's opened. */
@ContributesTo(AppScope::class)
@BindingContainer
object ProfileNavKeySerializers {
    @Provides
    @IntoSet
    fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(ProfileKey::class, ProfileKey.serializer())
            subclass(FavouritesKey::class, FavouritesKey.serializer())
            subclass(StatsKey::class, StatsKey.serializer())
        }
    }
}
