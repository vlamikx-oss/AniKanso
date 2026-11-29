// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.serialization.NavBackStackSerializer
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlin.test.Test
import kotlin.test.assertEquals

class NavKeyRegistrationTest {

    @Serializable
    private data object ListKey : NavKey

    @Serializable
    private data class DetailKey(val id: Int) : NavKey

    @Test
    fun backStackOfKeysRegisteredByDifferentModulesSurvivesSaveAndRestore() {
        val configuration = navSavedStateConfiguration(
            navKeySerializers = setOf(
                SerializersModule { polymorphic(NavKey::class) { subclass(ListKey::class, ListKey.serializer()) } },
                SerializersModule { polymorphic(NavKey::class) { subclass(DetailKey::class, DetailKey.serializer()) } },
            ),
        )
        val backStack = NavBackStack<NavKey>(ListKey, DetailKey(id = 7))

        val saved = encodeToSavedState(NavBackStackSerializer(), backStack, configuration)
        val restored = decodeFromSavedState(NavBackStackSerializer<NavKey>(), saved, configuration)

        assertEquals(listOf(ListKey, DetailKey(id = 7)), restored.toList())
    }
}
