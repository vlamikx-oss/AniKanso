// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.app.shared.generated.resources.Res
import dev.vlamikx.anikanso.app.shared.generated.resources.settings
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcut
import org.jetbrains.compose.resources.getString

/** A keyboard shortcut and the [name] of what it does, as a list of the app's shortcuts shows it. */
@Immutable
data class NamedShortcut(val name: String, val shortcut: KeyboardShortcut)

/**
 * Every keyboard shortcut of the app with its name, in the order a list of them shows: the destinations, the settings,
 * then the shortcuts of the screens ([AppShortcuts.ScreenShortcuts]). Android's Keyboard Shortcut Helper lists them,
 * and so does the desktop menu bar.
 */
suspend fun namedKeyboardShortcuts(): List<NamedShortcut> = buildList {
    TopLevelDestinations.forEach { destination ->
        destination.shortcut?.let { add(NamedShortcut(getString(destination.label), it)) }
    }
    add(NamedShortcut(getString(Res.string.settings), AppShortcuts.Settings))
    AppShortcuts.ScreenShortcuts.forEach { (shortcut, name) -> add(NamedShortcut(getString(name), shortcut)) }
}
