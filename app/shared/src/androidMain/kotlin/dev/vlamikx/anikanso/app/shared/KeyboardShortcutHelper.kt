// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import androidx.compose.ui.input.key.nativeKeyCode
import dev.vlamikx.anikanso.core.ui.KeyboardShortcut

/**
 * [shortcuts] as one group titled [title], for Android's Keyboard Shortcut Helper, which lists them when the user
 * presses Meta+/. An activity adds it in `onProvideKeyboardShortcuts`.
 */
fun keyboardShortcutGroup(title: String, shortcuts: List<NamedShortcut>): KeyboardShortcutGroup = KeyboardShortcutGroup(
    title,
    shortcuts.map { KeyboardShortcutInfo(it.name, it.shortcut.key.nativeKeyCode, it.shortcut.metaState) },
)

/** The modifiers of the shortcut, as Android's meta state flags. */
private val KeyboardShortcut.metaState: Int
    get() = (if (ctrl) KeyEvent.META_CTRL_ON else 0) or
        (if (shift) KeyEvent.META_SHIFT_ON else 0) or
        (if (alt) KeyEvent.META_ALT_ON else 0)
