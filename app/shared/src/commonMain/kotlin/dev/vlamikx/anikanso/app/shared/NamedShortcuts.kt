// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcut
import org.jetbrains.compose.resources.getString

/** A keyboard shortcut and the [name] of what it does, as a list of the app's shortcuts shows it. */
@Immutable
data class NamedShortcut(val name: String, val shortcut: KeyboardShortcut)

/**
 * Every keyboard shortcut of the app with its name, in the order a list of them shows: the destinations, then the
 * shortcuts of the screens ([AppShortcuts.ScreenShortcuts]). Android's Keyboard Shortcut Helper lists them, and so can
 * the desktop menu bar.
 */
suspend fun namedKeyboardShortcuts(): List<NamedShortcut> = TopLevelDestinations.mapNotNull { destination ->
    destination.shortcut?.let { NamedShortcut(getString(destination.label), it) }
} + AppShortcuts.ScreenShortcuts.map { (shortcut, name) -> NamedShortcut(getString(name), shortcut) }
