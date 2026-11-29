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
 * [themeMode] picks light, dark or the system theme. With [dynamicColor], Android 12+ takes its colours from the
 * wallpaper; everywhere else, and with [dynamicColor] off, they come from [SeedColor].
 */
@Composable
fun AniKansoTheme(
    themeMode: ThemeMode = ThemeMode.System,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark(systemDarkTheme())
    val dynamicScheme = if (dynamicColor) dynamicColorScheme(dark) else null
    val colorScheme = dynamicScheme ?: remember(dark) { seedColorScheme(SeedColor, dark) }
    SystemBarsFor(dark)
    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(LocalSpacing provides Spacing(), content = content)
    }
}

/** The app's own tokens, next to Material's in [MaterialTheme]. */
object AniKansoTheme {
    val spacing: Spacing
        @Composable
        @ReadOnlyComposable
        get() = LocalSpacing.current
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
