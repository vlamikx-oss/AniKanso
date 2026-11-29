// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key

/**
 * Java names a key after the character the keyboard layout types with it, so on a Slovak, Czech or French layout the
 * number row isn't digits: the key in the place of "2" is "ľ" there, and Ctrl+2 would never match. A key of the
 * number row is matched by its place instead, as a browser does. Only Linux is handled, the one desktop the app is
 * built for (ADR-0041); elsewhere the key stays as Java names it.
 */
internal actual fun KeyEvent.shortcutKey(): Key {
    if (key in DigitKeys || !IsLinux) return key
    val awtEvent = awtEventOrNull ?: return key
    return numberRowKey(awtEvent.paramString()) ?: key
}

/**
 * The digit key at the place of the key in an AWT key event, from the event's [paramString], or null when the key isn't
 * in the number row. The X11 keycode, which says where the key is, reaches the public API only in that text, as
 * `rawCode=11`. Keycodes 10 to 18 are the keys 1 to 9 on every Linux keyboard.
 */
internal fun numberRowKey(paramString: String): Key? {
    val rawCode = RawCode.find(paramString)?.groupValues?.get(1)?.toIntOrNull() ?: return null
    return DigitKeys.getOrNull(rawCode - FIRST_DIGIT_KEYCODE)
}

private val RawCode = Regex("""(?:^|,)rawCode=(\d+)""")

/** The X11 keycode of the key 1. The keys 2 to 9 follow it. */
private const val FIRST_DIGIT_KEYCODE = 10

private val IsLinux = System.getProperty("os.name").orEmpty().startsWith("Linux")
