// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

class PureBlackTest {

    @Test
    fun pureBlackReplacesTheDarkSurfaces() {
        val pureBlack = ThemeTone(dark = true, pureBlack = true).applyTo(DarkScheme)

        for ((role, expected) in PureBlackSurfaces) {
            assertEquals(expected, role.colorIn(pureBlack), role.name)
        }
    }

    @Test
    fun pureBlackKeepsTheAccentsAndTheContentColours() {
        val pureBlack = ThemeTone(dark = true, pureBlack = true).applyTo(DarkScheme)

        assertEquals(DarkScheme.primary, pureBlack.primary)
        assertEquals(DarkScheme.secondaryContainer, pureBlack.secondaryContainer)
        assertEquals(DarkScheme.onSurface, pureBlack.onSurface)
        assertEquals(DarkScheme.outline, pureBlack.outline)
    }

    @Test
    fun lightIgnoresPureBlack() {
        val scheme = seedColorScheme(Seed, dark = false)
        val pureBlack = ThemeTone(dark = false, pureBlack = true).applyTo(scheme)

        for ((role, _) in PureBlackSurfaces) {
            assertEquals(role.colorIn(scheme), role.colorIn(pureBlack), role.name)
        }
    }

    @Test
    fun aDarkSchemeWithoutPureBlackStaysAsItIs() {
        val dark = ThemeTone(dark = true, pureBlack = false).applyTo(DarkScheme)

        for ((role, _) in PureBlackSurfaces) {
            assertEquals(role.colorIn(DarkScheme), role.colorIn(dark), role.name)
        }
    }
}

private class Role(val name: String, val colorIn: (ColorScheme) -> Color)

private val Seed = checkNotNull(ColorSource.Vermilion.seed)
private val DarkScheme = seedColorScheme(Seed, dark = true)

private val PureBlackSurfaces = listOf(
    Role("background") { it.background } to Color(0xFF000000),
    Role("surface") { it.surface } to Color(0xFF000000),
    Role("surfaceDim") { it.surfaceDim } to Color(0xFF000000),
    Role("surfaceContainerLowest") { it.surfaceContainerLowest } to Color(0xFF000000),
    Role("surfaceContainerLow") { it.surfaceContainerLow } to Color(0xFF0B0B0C),
    Role("surfaceContainer") { it.surfaceContainer } to Color(0xFF121214),
    Role("surfaceContainerHigh") { it.surfaceContainerHigh } to Color(0xFF1A1A1D),
    Role("surfaceContainerHighest") { it.surfaceContainerHighest } to Color(0xFF232327),
    Role("surfaceBright") { it.surfaceBright } to Color(0xFF2A2A2E),
)
