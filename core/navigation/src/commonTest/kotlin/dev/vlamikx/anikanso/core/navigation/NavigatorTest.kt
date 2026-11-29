// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals

class NavigatorTest {

    private data class Key(val name: String) : NavKey

    @Test
    fun replaceAllLeavesOnlyTheGivenScreens() {
        val backStack = NavBackStack<NavKey>(Key("list"), Key("detail 1"), Key("settings"))

        Navigator(backStack).replaceAll(listOf(Key("list"), Key("detail 2")))

        assertEquals(listOf(Key("list"), Key("detail 2")), backStack.toList())
    }

    @Test
    fun replaceAllWithMoreScreensThanBefore() {
        val backStack = NavBackStack<NavKey>(Key("settings"))

        Navigator(backStack).replaceAll(listOf(Key("list"), Key("detail 2")))

        assertEquals(listOf(Key("list"), Key("detail 2")), backStack.toList())
    }
}
