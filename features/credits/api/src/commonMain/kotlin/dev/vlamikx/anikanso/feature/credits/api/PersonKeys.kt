// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.api

import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

// The serial name of each key is its link's path, so renaming one breaks the links already shared.

/** The page of the character [id]. Deep link: `/character/{id}`, as on AniList. */
@Serializable
@SerialName("character")
data class CharacterKey(val id: Int) : NavKey

/** The page of the staff member or voice actor [id]. Deep link: `/staff/{id}`, as on AniList. */
@Serializable
@SerialName("staff")
data class StaffKey(val id: Int) : NavKey

/** The page of the studio [id]. Deep link: `/studio/{id}`, as on AniList. */
@Serializable
@SerialName("studio")
data class StudioKey(val id: Int) : NavKey

/** The page of the character, the staff member or the studio [id]. AniList's ids overlap between the three. */
fun personKey(kind: PersonKind, id: Int): NavKey = when (kind) {
    PersonKind.CHARACTER -> CharacterKey(id)
    PersonKind.STAFF -> StaffKey(id)
    PersonKind.STUDIO -> StudioKey(id)
}

/** Registers the keys above. A key that is missing here crashes the desktop app when it's opened. */
@ContributesTo(AppScope::class)
@BindingContainer
object PersonNavKeySerializers {
    @Provides
    @IntoSet
    fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(CharacterKey::class, CharacterKey.serializer())
            subclass(StaffKey::class, StaffKey.serializer())
            subclass(StudioKey::class, StudioKey.serializer())
        }
    }
}
