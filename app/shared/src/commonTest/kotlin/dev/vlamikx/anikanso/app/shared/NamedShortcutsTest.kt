// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.ui.input.key.Key
import dev.vlamikx.anikanso.core.ui.KeyboardShortcut
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class NamedShortcutsTest {

    @Test
    fun everyShortcutIsListedWithWhatItDoes() = runTest {
        assertEquals(
            listOf(
                NamedShortcut("Home", KeyboardShortcut(Key.One, ctrl = true)),
                NamedShortcut("Library", KeyboardShortcut(Key.Two, ctrl = true)),
                NamedShortcut("Discover", KeyboardShortcut(Key.Three, ctrl = true)),
                NamedShortcut("Profile", KeyboardShortcut(Key.Four, ctrl = true)),
                NamedShortcut("Settings", KeyboardShortcut(Key.Comma, ctrl = true)),
                NamedShortcut("Back", KeyboardShortcut(Key.DirectionLeft, alt = true)),
                NamedShortcut("Refresh", KeyboardShortcut(Key.R, ctrl = true)),
                NamedShortcut("Search", KeyboardShortcut(Key.F, ctrl = true)),
            ),
            namedKeyboardShortcuts(),
        )
    }
}
