// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import org.jetbrains.skiko.SystemTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopSystemThemeTest {

    @Test
    fun aDarkDesktopIsDark() {
        assertEquals(true, SystemTheme.DARK.isDarkOrNull())
    }

    @Test
    fun aLightDesktopIsLight() {
        assertEquals(false, SystemTheme.LIGHT.isDarkOrNull())
    }

    @Test
    fun aDesktopWhoseThemeCantBeReadIsUnknownRatherThanLight() {
        assertNull(SystemTheme.UNKNOWN.isDarkOrNull())
    }

    @Test
    fun systemModeOnADesktopWhoseThemeCantBeReadIsLight() {
        assertEquals(false, ThemeMode.System.isDark(SystemTheme.UNKNOWN.isDarkOrNull()))
    }
}
