// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutState
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** The items of the desktop menu bar run what their shortcuts run. The menu bar itself needs a window. */
@OptIn(ExperimentalTestApi::class)
class MenuBarItemsTest {

    @Test
    fun eachItemRunsWhatItsShortcutRunsAndIsDisabledWhileItsShortcutRunsNothing() = runComposeUiTest {
        val ran = mutableListOf<String>()
        val state = KeyboardShortcutState()
        val settings = TopLevelDestinations.last().shortcut!!
        setContent {
            KeyboardShortcutRoot(actions = mapOf(settings to { ran += "settings" }), state = state) {
                KeyboardShortcutAction(AppShortcuts.Back) { ran += "back" }
            }
        }
        waitForIdle()

        val items = menuBarItems(runBlocking { namedKeyboardShortcuts() }, state).associateBy { it.name }
        items.getValue("Settings").action?.invoke()
        items.getValue("Back").action?.invoke()

        assertEquals(listOf("settings", "back"), ran)
        assertEquals(null, items.getValue("Refresh").action, "Refresh is enabled while no screen can refresh")
        assertEquals(AppShortcuts.Back, items.getValue("Back").shortcut)
    }
}
