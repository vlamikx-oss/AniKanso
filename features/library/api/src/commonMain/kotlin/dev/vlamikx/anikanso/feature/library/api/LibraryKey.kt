// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.api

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
 * The Library screen. Deep link: `/library`. The serial name is the link's path, so renaming it
 * breaks the links already shared.
 */
@Serializable
@SerialName("library")
data object LibraryKey : NavKey

/** The sheet that edits the Library entry of the media [mediaId], or adds one. Deep link: `/entry/<id>`. */
@Serializable
@SerialName("entry")
data class EditEntryKey(val mediaId: Int) : NavKey

/** Registers the Library's keys. A key that is missing here crashes the desktop app when it's opened. */
@ContributesTo(AppScope::class)
@BindingContainer
object LibraryNavKeySerializers {
    @Provides
    @IntoSet
    fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(LibraryKey::class, LibraryKey.serializer())
            subclass(EditEntryKey::class, EditEntryKey.serializer())
        }
    }
}
