// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * Where the app's colours come from: the wallpaper, the app's own vermilion or one of eight accents (ADR-0074). [seed] is
 * the colour the scheme is generated from, or null for [Wallpaper], whose scheme the system generates.
 */
enum class ColorSource(val seed: Color?) {
    /** The colours Android derives from the wallpaper. Only Android has them. */
    Wallpaper(null),

    /** The app's own colour, the seal's on its icon. Android's vermilion in `colors.xml` is the same. */
    Vermilion(VermilionSeed),
    Red(RedSeed),
    Orange(OrangeSeed),
    Yellow(YellowSeed),
    Green(GreenSeed),
    Teal(TealSeed),
    Blue(BlueSeed),
    Purple(PurpleSeed),
    Pink(PinkSeed),
    ;

    /**
     * The source the app draws with. [Wallpaper] is [Vermilion] where there is no dynamic colour, such as on the
     * desktop; every other source is itself.
     */
    fun resolve(dynamicColorAvailable: Boolean): ColorSource =
        if (this == Wallpaper && !dynamicColorAvailable) Vermilion else this
}

/**
 * The colour that stands for this source where the user picks one: its seed, or the wallpaper's own colour now. Null for
 * [ColorSource.Wallpaper] where there is no dynamic colour, so where it can't be picked.
 */
@Composable
@ReadOnlyComposable
fun ColorSource.swatchColor(): Color? = seed ?: dynamicColorScheme(LocalThemeTone.current.dark)?.primary

private val VermilionSeed = Color(0xFFD9381E)
private val RedSeed = Color(0xFFE53935)
private val OrangeSeed = Color(0xFFFB8C00)
private val YellowSeed = Color(0xFFFDD835)
private val GreenSeed = Color(0xFF43A047)
private val TealSeed = Color(0xFF00897B)
private val BlueSeed = Color(0xFF1E88E5)
private val PurpleSeed = Color(0xFF8E24AA)
private val PinkSeed = Color(0xFFD81B60)
