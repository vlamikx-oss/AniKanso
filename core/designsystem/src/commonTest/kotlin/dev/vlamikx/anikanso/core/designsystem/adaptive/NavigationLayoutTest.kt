// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.adaptive

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class NavigationLayoutTest {

    @Test
    fun aPhoneInPortraitGetsABar() {
        assertEquals(NavigationLayout.Bar, navigationLayoutFor(windowWidth = 411.dp))
    }

    @Test
    fun theBarStaysUpToJustBelowMediumWidth() {
        assertEquals(NavigationLayout.Bar, navigationLayoutFor(windowWidth = 599.dp))
    }

    @Test
    fun aMediumWidthWindowGetsARail() {
        assertEquals(NavigationLayout.Rail, navigationLayoutFor(windowWidth = 600.dp))
    }

    @Test
    fun aDesktopWindowGetsARail() {
        assertEquals(NavigationLayout.Rail, navigationLayoutFor(windowWidth = 1280.dp))
    }
}
