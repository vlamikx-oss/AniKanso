// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

class ColorSourceTest {

    @Test
    fun onlyWallpaperNeedsDynamicColour() {
        // Each source, and what it resolves to with and without dynamic colour.
        val expected = mapOf(
            ColorSource.Wallpaper to (ColorSource.Wallpaper to ColorSource.Vermilion),
            ColorSource.Vermilion to (ColorSource.Vermilion to ColorSource.Vermilion),
            ColorSource.Red to (ColorSource.Red to ColorSource.Red),
            ColorSource.Orange to (ColorSource.Orange to ColorSource.Orange),
            ColorSource.Yellow to (ColorSource.Yellow to ColorSource.Yellow),
            ColorSource.Green to (ColorSource.Green to ColorSource.Green),
            ColorSource.Teal to (ColorSource.Teal to ColorSource.Teal),
            ColorSource.Blue to (ColorSource.Blue to ColorSource.Blue),
            ColorSource.Purple to (ColorSource.Purple to ColorSource.Purple),
            ColorSource.Pink to (ColorSource.Pink to ColorSource.Pink),
        )

        val actual = ColorSource.entries.associateWith {
            it.resolve(dynamicColorAvailable = true) to it.resolve(dynamicColorAvailable = false)
        }

        assertEquals(expected, actual)
    }

    @Test
    fun everySourceButWallpaperHasItsSeed() {
        val expected = mapOf(
            ColorSource.Wallpaper to null,
            ColorSource.Vermilion to Color(0xFFD9381E),
            ColorSource.Red to Color(0xFFE53935),
            ColorSource.Orange to Color(0xFFFB8C00),
            ColorSource.Yellow to Color(0xFFFDD835),
            ColorSource.Green to Color(0xFF43A047),
            ColorSource.Teal to Color(0xFF00897B),
            ColorSource.Blue to Color(0xFF1E88E5),
            ColorSource.Purple to Color(0xFF8E24AA),
            ColorSource.Pink to Color(0xFFD81B60),
        )

        assertEquals(expected, ColorSource.entries.associateWith { it.seed })
    }
}
