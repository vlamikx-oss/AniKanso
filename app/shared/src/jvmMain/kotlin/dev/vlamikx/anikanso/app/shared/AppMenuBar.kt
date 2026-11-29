// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import dev.vlamikx.anikanso.app.shared.generated.resources.Res
import dev.vlamikx.anikanso.app.shared.generated.resources.menu_actions
import dev.vlamikx.anikanso.core.ui.KeyboardShortcut
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutState
import org.jetbrains.compose.resources.stringResource

/**
 * The window's menu bar: every keyboard shortcut of the app as an item, with the shortcut written beside it. An item
 * runs what its shortcut runs, taken from [shortcuts], and is disabled while the shortcut runs nothing, such as Back
 * while no screen can go back.
 *
 * Pressing a shortcut doesn't reach the menu: the app's keyboard handling runs it and consumes the key, and Swing
 * leaves a consumed key alone. So each shortcut runs once, through [shortcuts], however it was given.
 */
@Composable
internal fun FrameWindowScope.AppMenuBar(shortcuts: KeyboardShortcutState) {
    val named by produceState(emptyList<NamedShortcut>()) { value = namedKeyboardShortcuts() }
    MenuBar {
        Menu(stringResource(Res.string.menu_actions)) {
            menuBarItems(named, shortcuts).forEach { item ->
                Item(
                    text = item.name,
                    onClick = { item.action?.invoke() },
                    enabled = item.action != null,
                    shortcut = item.shortcut.toKeyShortcut(),
                )
            }
        }
    }
}

/** An item of the menu bar: what it is called, its shortcut, and what it runs, or null while it runs nothing. */
internal class MenuBarItem(val name: String, val shortcut: KeyboardShortcut, val action: (() -> Unit)?)

/** The menu bar's items for the app's [shortcuts], each running what [state] says its shortcut runs now. */
internal fun menuBarItems(shortcuts: List<NamedShortcut>, state: KeyboardShortcutState): List<MenuBarItem> =
    shortcuts.map { MenuBarItem(it.name, it.shortcut, state.actionFor(it.shortcut)) }

/** The shortcut as Swing writes it beside a menu item. */
private fun KeyboardShortcut.toKeyShortcut() = KeyShortcut(key, ctrl = ctrl, shift = shift, alt = alt)
