// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SeedColorSchemeTest {

    private val vermilion = checkNotNull(ColorSource.Vermilion.seed)

    @Test
    fun theLightSchemeHasALightBackgroundAndDarkText() {
        val scheme = seedColorScheme(vermilion, dark = false)

        assertTrue(scheme.background.luminance() > 0.8f, "background ${scheme.background}")
        assertTrue(scheme.onBackground.luminance() < 0.1f, "onBackground ${scheme.onBackground}")
    }

    @Test
    fun theDarkSchemeHasADarkBackgroundAndLightText() {
        val scheme = seedColorScheme(vermilion, dark = true)

        assertTrue(scheme.background.luminance() < 0.05f, "background ${scheme.background}")
        assertTrue(scheme.onBackground.luminance() > 0.7f, "onBackground ${scheme.onBackground}")
    }

    @Test
    fun theSeedDecidesThePrimaryColour() {
        val green = seedColorScheme(Color(0xFF2E7D32), dark = false)
        val purple = seedColorScheme(Color(0xFF6A1B9A), dark = false)

        assertNotEquals(green.primary, purple.primary)
        assertTrue(green.primary.green > green.primary.red, "green seed, primary ${green.primary}")
        assertTrue(purple.primary.blue > purple.primary.green, "purple seed, primary ${purple.primary}")
    }

    @Test
    fun primaryTextIsReadableOnPrimary() {
        for (dark in listOf(false, true)) {
            val scheme = seedColorScheme(vermilion, dark)
            val contrast = contrastRatio(scheme.primary, scheme.onPrimary)
            assertTrue(contrast >= 4.5, "dark=$dark contrast $contrast")
        }
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }
}
