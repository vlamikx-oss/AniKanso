// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext

/** Android always knows its theme. */
@Composable
@ReadOnlyComposable
internal actual fun systemDarkTheme(): Boolean? = isSystemInDarkTheme()

/**
 * Draws the app edge to edge again, with the bars' icons for the app's theme instead of the system's. The scrim behind
 * 3-button navigation is the system's own. The activity's own `enableEdgeToEdge()` runs before the theme is known.
 */
@Composable
internal actual fun SystemBarsFor(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    @Suppress("UnnecessaryLaunchedEffect") // Keyed, so it runs when the theme changes, not on every recomposition.
    LaunchedEffect(activity, dark) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}

/** The colours the system derives from the wallpaper. */
@Composable
@ReadOnlyComposable
internal actual fun dynamicColorScheme(dark: Boolean): ColorScheme? {
    val context = LocalContext.current
    return if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}
