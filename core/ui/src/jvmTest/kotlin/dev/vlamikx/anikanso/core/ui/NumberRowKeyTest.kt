// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The digit key at a position of the number row, whatever the keyboard layout types there. The events are what AWT
 * reported on Linux with a Slovak layout, where the number row types "+ľšč…" and AWT names the keys after that.
 */
class NumberRowKeyTest {

    @Test
    fun theKeyThatTypesAnLWithCaronOnASlovakLayoutIsTwo() {
        assertEquals(Key.Two, numberRowKey(SLOVAK_TWO))
    }

    @Test
    fun theKeyThatTypesAPlusOnASlovakLayoutIsOne() {
        assertEquals(Key.One, numberRowKey(SLOVAK_ONE))
    }

    @Test
    fun theLastKeyOfTheDigitsIsNine() {
        assertEquals(Key.Nine, numberRowKey(SLOVAK_NINE))
    }

    @Test
    fun aKeyOutsideTheNumberRowIsNoDigit() {
        assertNull(numberRowKey(LETTER_R))
    }

    @Test
    fun anEventWithoutAnX11KeycodeIsNoDigit() {
        assertNull(numberRowKey("KEY_PRESSED,keyCode=50,keyText=2,keyChar='2',keyLocation=KEY_LOCATION_STANDARD"))
    }
}

private const val SLOVAK_TWO = "KEY_PRESSED,keyCode=0,keyText=Unknown keyCode: 0x0,keyChar='2',modifiers=Ctrl," +
    "extModifiers=Ctrl,keyLocation=KEY_LOCATION_UNKNOWN,rawCode=11,primaryLevelUnicode=318,scancode=0," +
    "extendedKeyCode=0x100013e"

private const val SLOVAK_ONE = "KEY_PRESSED,keyCode=521,keyText=Plus,keyChar='+',modifiers=Ctrl,extModifiers=Ctrl," +
    "keyLocation=KEY_LOCATION_STANDARD,rawCode=10,primaryLevelUnicode=43,scancode=0,extendedKeyCode=0x209"

private const val SLOVAK_NINE = "KEY_PRESSED,keyCode=0,keyText=Unknown keyCode: 0x0,keyChar='9',modifiers=Ctrl," +
    "extModifiers=Ctrl,keyLocation=KEY_LOCATION_UNKNOWN,rawCode=18,primaryLevelUnicode=237,scancode=0," +
    "extendedKeyCode=0x10000ed"

private const val LETTER_R = "KEY_PRESSED,keyCode=82,keyText=R,keyChar='r',modifiers=Ctrl,extModifiers=Ctrl," +
    "keyLocation=KEY_LOCATION_STANDARD,rawCode=27,primaryLevelUnicode=114,scancode=0,extendedKeyCode=0x52"
