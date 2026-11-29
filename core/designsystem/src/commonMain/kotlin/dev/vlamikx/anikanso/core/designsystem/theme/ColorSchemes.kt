// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.MaterialKolors
import com.materialkolor.PaletteStyle
import com.materialkolor.ktx.toDynamicScheme

/**
 * The app's brand colour. Every colour of the seed scheme is derived from it. Change it to rebrand a fork; dynamic
 * colour on Android 12+ replaces it with the wallpaper's colours.
 */
val SeedColor: Color = Color(0xFF3F7D20)

/** A Material 3 colour scheme generated from [seed], as Android 12+ generates one from the wallpaper. */
fun seedColorScheme(seed: Color, dark: Boolean): ColorScheme {
    val colors = MaterialKolors(seed.toDynamicScheme(isDark = dark, style = PaletteStyle.TonalSpot))
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return with(colors) {
        base.copy(
            primary = primary(),
            onPrimary = onPrimary(),
            primaryContainer = primaryContainer(),
            onPrimaryContainer = onPrimaryContainer(),
            inversePrimary = inversePrimary(),
            secondary = secondary(),
            onSecondary = onSecondary(),
            secondaryContainer = secondaryContainer(),
            onSecondaryContainer = onSecondaryContainer(),
            tertiary = tertiary(),
            onTertiary = onTertiary(),
            tertiaryContainer = tertiaryContainer(),
            onTertiaryContainer = onTertiaryContainer(),
            background = background(),
            onBackground = onBackground(),
            surface = surface(),
            onSurface = onSurface(),
            surfaceVariant = surfaceVariant(),
            onSurfaceVariant = onSurfaceVariant(),
            surfaceTint = surfaceTint(),
            inverseSurface = inverseSurface(),
            inverseOnSurface = inverseOnSurface(),
            error = error(),
            onError = onError(),
            errorContainer = errorContainer(),
            onErrorContainer = onErrorContainer(),
            outline = outline(),
            outlineVariant = outlineVariant(),
            scrim = scrim(),
            surfaceBright = surfaceBright(),
            surfaceContainer = surfaceContainer(),
            surfaceContainerHigh = surfaceContainerHigh(),
            surfaceContainerHighest = surfaceContainerHighest(),
            surfaceContainerLow = surfaceContainerLow(),
            surfaceContainerLowest = surfaceContainerLowest(),
            surfaceDim = surfaceDim(),
            primaryFixed = primaryFixed(),
            primaryFixedDim = primaryFixedDim(),
            onPrimaryFixed = onPrimaryFixed(),
            onPrimaryFixedVariant = onPrimaryFixedVariant(),
            secondaryFixed = secondaryFixed(),
            secondaryFixedDim = secondaryFixedDim(),
            onSecondaryFixed = onSecondaryFixed(),
            onSecondaryFixedVariant = onSecondaryFixedVariant(),
            tertiaryFixed = tertiaryFixed(),
            tertiaryFixedDim = tertiaryFixedDim(),
            onTertiaryFixed = onTertiaryFixed(),
            onTertiaryFixedVariant = onTertiaryFixedVariant(),
        )
    }
}
