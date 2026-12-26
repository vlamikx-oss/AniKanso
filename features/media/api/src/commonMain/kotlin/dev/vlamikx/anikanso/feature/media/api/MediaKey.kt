// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.api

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

/** Media details: the page of the anime or manga whose AniList id is [id]. Deep link: `/media/{id}`, such as `/media/1`. */
@Serializable
@SerialName("media")
data class MediaKey(val id: Int) : NavKey

/** Registers the Feature's keys. A key that is missing here crashes the desktop app when it's opened. */
@ContributesTo(AppScope::class)
@BindingContainer
object MediaNavKeySerializers {
    @Provides
    @IntoSet
    fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(MediaKey::class, MediaKey.serializer())
        }
    }
}
