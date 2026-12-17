// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.materialkolor.MaterialKolors
import com.materialkolor.PaletteStyle
import com.materialkolor.ktx.toDynamicScheme

enum class Variant(val key: String, val label: String, val pitch: String) {
    A("A", "Shelf", "Tonal cards; covers lead; a progress bar and a separate +1 button; banner hero"),
    B("B", "Ink", "Quiet lists and serif titles; the ensō ring is both progress and +1; cover colour as an accent only"),
    C("C", "Poster", "Cover art first: a poster grid as Standard; an immersive, cover-tinted details screen"),
    F("F", "Final", "The owner's pick (ADR-0074): Shelf, the vermilion seed, the cover theming all of Media details, the sumi ensō icon"),
}

/** The design tokens a variant proposes. The Theme screen lists them. */
data class VariantTokens(
    val appStyle: PaletteStyle,
    val coverStyle: PaletteStyle,
    /** Whether the cover colour re-themes the whole details screen, or only its accent roles. */
    val coverRethemesScreen: Boolean,
    val shapes: Shapes,
    val typography: Typography,
    val coverCorner: Dp,
    /** Home's and Library's minimum column width, for the Standard item. */
    val standardMinColumn: Dp,
    val compactMinColumn: Dp,
    val posterWidth: Dp,
    val maxContentWidth: Dp,
)

val LocalTokens = staticCompositionLocalOf { tokensFor(Variant.A) }
val LocalDark = staticCompositionLocalOf { false }
val LocalAmoled = staticCompositionLocalOf { false }

fun tokensFor(variant: Variant): VariantTokens = when (variant) {
    Variant.A, Variant.F -> VariantTokens(
        appStyle = PaletteStyle.TonalSpot,
        coverStyle = PaletteStyle.TonalSpot,
        coverRethemesScreen = true,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(32.dp),
        ),
        typography = Typography(),
        coverCorner = 12.dp,
        standardMinColumn = 340.dp,
        compactMinColumn = 340.dp,
        posterWidth = 128.dp,
        maxContentWidth = 840.dp,
    )
    Variant.B -> VariantTokens(
        appStyle = PaletteStyle.Neutral,
        coverStyle = PaletteStyle.Fidelity,
        coverRethemesScreen = false,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(2.dp),
            small = RoundedCornerShape(4.dp),
            medium = RoundedCornerShape(6.dp),
            large = RoundedCornerShape(8.dp),
            extraLarge = RoundedCornerShape(12.dp),
        ),
        typography = serifHeadings(Typography()),
        coverCorner = 3.dp,
        standardMinColumn = 360.dp,
        compactMinColumn = 360.dp,
        posterWidth = 112.dp,
        maxContentWidth = 720.dp,
    )
    Variant.C -> VariantTokens(
        appStyle = PaletteStyle.Expressive,
        coverStyle = PaletteStyle.Content,
        coverRethemesScreen = true,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(20.dp),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        typography = boldHeadings(Typography()),
        coverCorner = 12.dp,
        standardMinColumn = 116.dp,
        compactMinColumn = 360.dp,
        posterWidth = 132.dp,
        maxContentWidth = 1040.dp,
    )
}

private fun serifHeadings(t: Typography): Typography {
    fun TextStyle.serif() = copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal)
    return t.copy(
        displayLarge = t.displayLarge.serif(),
        displayMedium = t.displayMedium.serif(),
        displaySmall = t.displaySmall.serif(),
        headlineLarge = t.headlineLarge.serif(),
        headlineMedium = t.headlineMedium.serif(),
        headlineSmall = t.headlineSmall.serif(),
        titleLarge = t.titleLarge.serif(),
        labelSmall = t.labelSmall.copy(letterSpacing = 0.8.sp),
    )
}

private fun boldHeadings(t: Typography): Typography {
    fun TextStyle.bold() = copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp)
    return t.copy(
        displaySmall = t.displaySmall.bold(),
        headlineLarge = t.headlineLarge.bold(),
        headlineMedium = t.headlineMedium.bold(),
        headlineSmall = t.headlineSmall.bold(),
        titleLarge = t.titleLarge.bold(),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.Bold),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.Bold),
    )
}

// --- Colour ------------------------------------------------------------------------------------------------------

enum class ColorSource(val label: String) {
    Brand("Brand"),
    Wallpaper("Dynamic (wallpaper)"),
    Accent("Custom accent"),
}

data class Swatch(val name: String, val color: Color)

/** Candidate brand colours: the seed where dynamic colour isn't available (desktop, Android < 12). */
val BrandSeeds = listOf(
    Swatch("Vermilion", Color(0xFFD9381E)),
    Swatch("Indigo", Color(0xFF3A4F7A)),
    Swatch("Matcha", Color(0xFF6B8E23)),
    Swatch("Template green", Color(0xFF3F7D20)),
)

/** Stand-ins for a wallpaper's colour: Android 12+ builds the same TonalSpot scheme from it. */
val WallpaperSeeds = listOf(
    Swatch("Dusk wallpaper", Color(0xFF6B5B95)),
    Swatch("Sea wallpaper", Color(0xFF2E86AB)),
    Swatch("Moss wallpaper", Color(0xFF4F6F52)),
    Swatch("Peach wallpaper", Color(0xFFE8A87C)),
)

/** The custom accent colours a person can pick in Settings. */
val AccentSeeds = listOf(
    Swatch("Red", Color(0xFFE53935)),
    Swatch("Orange", Color(0xFFFB8C00)),
    Swatch("Yellow", Color(0xFFFDD835)),
    Swatch("Green", Color(0xFF43A047)),
    Swatch("Teal", Color(0xFF00897B)),
    Swatch("Blue", Color(0xFF1E88E5)),
    Swatch("Purple", Color(0xFF8E24AA)),
    Swatch("Pink", Color(0xFFD81B60)),
)

fun schemeFrom(seed: Color, dark: Boolean, style: PaletteStyle, amoled: Boolean): ColorScheme {
    val colors = MaterialKolors(seed.toDynamicScheme(isDark = dark, style = style))
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = with(colors) {
        base.copy(
            primary = primary(), onPrimary = onPrimary(),
            primaryContainer = primaryContainer(), onPrimaryContainer = onPrimaryContainer(),
            inversePrimary = inversePrimary(),
            secondary = secondary(), onSecondary = onSecondary(),
            secondaryContainer = secondaryContainer(), onSecondaryContainer = onSecondaryContainer(),
            tertiary = tertiary(), onTertiary = onTertiary(),
            tertiaryContainer = tertiaryContainer(), onTertiaryContainer = onTertiaryContainer(),
            background = background(), onBackground = onBackground(),
            surface = surface(), onSurface = onSurface(),
            surfaceVariant = surfaceVariant(), onSurfaceVariant = onSurfaceVariant(),
            surfaceTint = surfaceTint(),
            inverseSurface = inverseSurface(), inverseOnSurface = inverseOnSurface(),
            error = error(), onError = onError(),
            errorContainer = errorContainer(), onErrorContainer = onErrorContainer(),
            outline = outline(), outlineVariant = outlineVariant(), scrim = scrim(),
            surfaceBright = surfaceBright(), surfaceDim = surfaceDim(),
            surfaceContainer = surfaceContainer(),
            surfaceContainerHigh = surfaceContainerHigh(),
            surfaceContainerHighest = surfaceContainerHighest(),
            surfaceContainerLow = surfaceContainerLow(),
            surfaceContainerLowest = surfaceContainerLowest(),
        )
    }
    return if (dark && amoled) scheme.amoled() else scheme
}

/** AMOLED black: the background and surface are pure black, and the containers step up from it in neutral greys. */
fun ColorScheme.amoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0C),
    surfaceContainer = Color(0xFF121214),
    surfaceContainerHigh = Color(0xFF1A1A1D),
    surfaceContainerHighest = Color(0xFF232327),
    surfaceBright = Color(0xFF2A2A2E),
)

@Composable
fun PrototypeTheme(scheme: ColorScheme, tokens: VariantTokens, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, shapes = tokens.shapes, typography = tokens.typography) {
        CompositionLocalProvider(LocalTokens provides tokens, content = content)
    }
}

/**
 * The details screen's theme from the cover colour. A variant either re-themes the whole screen from it, or keeps
 * the app's surfaces and takes only the accent roles from it.
 */
@Composable
fun CoverTheme(color: Color?, content: @Composable () -> Unit) {
    val tokens = LocalTokens.current
    val dark = LocalDark.current
    val amoled = LocalAmoled.current
    if (color == null) return content()
    val app = MaterialTheme.colorScheme
    val cover = remember(color, dark, amoled, tokens) { schemeFrom(color, dark, tokens.coverStyle, amoled) }
    val scheme = if (tokens.coverRethemesScreen) {
        cover
    } else {
        app.copy(
            primary = cover.primary, onPrimary = cover.onPrimary,
            primaryContainer = cover.primaryContainer, onPrimaryContainer = cover.onPrimaryContainer,
            secondaryContainer = cover.secondaryContainer, onSecondaryContainer = cover.onSecondaryContainer,
            surfaceTint = cover.surfaceTint,
        )
    }
    MaterialTheme(colorScheme = scheme, shapes = tokens.shapes, typography = tokens.typography, content = content)
}
