// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import org.jetbrains.skiko.SystemTheme
import org.jetbrains.skiko.currentSystemTheme

/**
 * Compose's `isSystemInDarkTheme()` says light both for a light desktop and for one it can't read, which is most Linux
 * desktops. Skiko tells the two apart. Reading Compose's value too keeps this up to date: Compose reads the theme
 * again when the window gets focus.
 */
@Composable
@ReadOnlyComposable
internal actual fun systemDarkTheme(): Boolean? = if (isSystemInDarkTheme()) true else currentSystemTheme.isDarkOrNull()

internal fun SystemTheme.isDarkOrNull(): Boolean? = when (this) {
    SystemTheme.DARK -> true
    SystemTheme.LIGHT -> false
    SystemTheme.UNKNOWN -> null
}

/** The window's title bar belongs to the desktop, which draws it in its own theme. */
@Composable
internal actual fun SystemBarsFor(dark: Boolean) = Unit

/** Desktop has no wallpaper colours to follow, so it always uses the seed scheme. */
@Composable
@ReadOnlyComposable
internal actual fun dynamicColorScheme(dark: Boolean): ColorScheme? = null
