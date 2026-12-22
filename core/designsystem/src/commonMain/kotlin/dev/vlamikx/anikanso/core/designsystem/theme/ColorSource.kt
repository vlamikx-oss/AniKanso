// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Where the app's colours come from: the wallpaper, the app's own vermilion or one of eight accents (ADR-0074). [seed] is
 * the colour the scheme is generated from, or null for [Wallpaper], whose scheme the system generates.
 */
enum class ColorSource(val seed: Color?) {
    /** The colours Android derives from the wallpaper. Only Android has them. */
    Wallpaper(null),

    /** The app's own colour, the seal's on its icon. Android's vermilion in `colors.xml` is the same. */
    Vermilion(Color(0xFFD9381E)),
    Red(Color(0xFFE53935)),
    Orange(Color(0xFFFB8C00)),
    Yellow(Color(0xFFFDD835)),
    Green(Color(0xFF43A047)),
    Teal(Color(0xFF00897B)),
    Blue(Color(0xFF1E88E5)),
    Purple(Color(0xFF8E24AA)),
    Pink(Color(0xFFD81B60)),
    ;

    /**
     * The source the app draws with. [Wallpaper] is [Vermilion] where there is no dynamic colour, such as on the
     * desktop; every other source is itself.
     */
    fun resolve(dynamicColorAvailable: Boolean): ColorSource =
        if (this == Wallpaper && !dynamicColorAvailable) Vermilion else this
}
