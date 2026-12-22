// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember

/**
 * The app's theme: Material 3 with the app's colours and tokens. Wrap the whole app in it once.
 *
 * [themeMode] picks light, dark or the system theme, and [colorSource] the colours, which are vermilion where Wallpaper
 * isn't available. [pureBlack] makes the dark theme's background black, and changes nothing in the light one.
 */
@Composable
fun AniKansoTheme(
    themeMode: ThemeMode = ThemeMode.System,
    colorSource: ColorSource = ColorSource.Wallpaper,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val tone = ThemeTone(dark = themeMode.isDark(systemDarkTheme()), pureBlack = pureBlack)
    val wallpaperScheme = if (colorSource == ColorSource.Wallpaper) dynamicColorScheme(tone.dark) else null
    val seed = colorSource.resolve(dynamicColorAvailable = wallpaperScheme != null).seed
    val colorScheme = remember(wallpaperScheme, seed, tone) {
        tone.applyTo(wallpaperScheme ?: seedColorScheme(checkNotNull(seed), tone.dark))
    }
    SystemBarsFor(tone.dark)
    MaterialTheme(colorScheme = colorScheme, shapes = AniKansoShapes) {
        CompositionLocalProvider(LocalSpacing provides Spacing(), LocalThemeTone provides tone, content = content)
    }
}

/** The app's own tokens, next to Material's in [MaterialTheme]. */
object AniKansoTheme {
    val spacing: Spacing
        @Composable
        @ReadOnlyComposable
        get() = LocalSpacing.current

    /** The same for every theme, so code outside a composable reads them too. */
    val sizes: Sizes = Sizes()
}

/** Whether the system theme is dark, or null when the app can't read it. */
@Composable
@ReadOnlyComposable
internal expect fun systemDarkTheme(): Boolean?

/**
 * Makes the system's own bars, such as Android's status bar, readable on a [dark] or light app. Without it they would
 * follow the system's theme, which isn't the app's when the user picked one.
 */
@Composable
internal expect fun SystemBarsFor(dark: Boolean)

/** The platform's own colours for [dark], or null where there are none. */
@Composable
@ReadOnlyComposable
internal expect fun dynamicColorScheme(dark: Boolean): ColorScheme?
