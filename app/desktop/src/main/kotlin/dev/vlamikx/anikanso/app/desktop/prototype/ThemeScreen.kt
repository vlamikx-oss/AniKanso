// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ThemeTokensScreen(variant: Variant, ui: Ui) {
    val t = LocalTokens.current
    val cs = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).padding(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("Theme tokens · ${variant.key} ${variant.label}", style = type.headlineSmall)
        Text(variant.pitch, style = type.bodyMedium, color = cs.onSurfaceVariant)

        Section("Tokens this variant proposes")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TokenRow("App palette style (brand or custom accent seed)", t.appStyle.name)
            TokenRow("Dynamic colour (Android 12+ wallpaper)", "TonalSpot, as Android builds it")
            TokenRow("Cover-colour palette style", t.coverStyle.name)
            TokenRow("Cover colour on Media details", if (t.coverRethemesScreen) "re-themes the whole screen" else "accent roles only, app surfaces kept")
            TokenRow("AMOLED black", "background and surface #000, containers step up in neutral greys")
            TokenRow("Standard item: minimum column width", "${t.standardMinColumn.value.toInt()} dp")
            TokenRow("Compact item: minimum column width", "${t.compactMinColumn.value.toInt()} dp")
            TokenRow("Poster width (Discover rows, section rows)", "${t.posterWidth.value.toInt()} dp")
            TokenRow("Cover corner", "${t.coverCorner.value.toInt()} dp")
            TokenRow("Max content width (Profile, Media details on wide windows)", "${t.maxContentWidth.value.toInt()} dp")
        }

        Section("Shapes")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(
                "extraSmall" to MaterialTheme.shapes.extraSmall,
                "small" to MaterialTheme.shapes.small,
                "medium" to MaterialTheme.shapes.medium,
                "large" to MaterialTheme.shapes.large,
                "extraLarge" to MaterialTheme.shapes.extraLarge,
            ).forEach { (name, shape) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp).clip(shape).background(cs.primaryContainer))
                    Text(name, style = type.labelSmall)
                }
            }
        }

        Section("Type")
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Kusuriya no Hitorigoto", style = type.headlineMedium)
            Text("Section title · Characters", style = type.titleLarge)
            Text("List item title · Ao no Hako Season 2", style = type.titleMedium)
            Text("Body · Maomao, a young woman trained in the art of herbal medicine, is forced to work as a lowly servant…", style = type.bodyMedium)
            Text("Label · TV · 12 episodes · Airing", style = type.labelLarge)
            Text("Small label · EP 7 IN 2D 4H", style = type.labelSmall)
        }

        Section("App colours (change the colour source, dark and AMOLED in the strip above)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "primary" to cs.primary, "onPrimary" to cs.onPrimary,
                "primaryContainer" to cs.primaryContainer, "secondary" to cs.secondary,
                "secondaryContainer" to cs.secondaryContainer, "tertiary" to cs.tertiary,
                "tertiaryContainer" to cs.tertiaryContainer, "background" to cs.background,
                "surfaceContainerLow" to cs.surfaceContainerLow, "surfaceContainer" to cs.surfaceContainer,
                "surfaceContainerHigh" to cs.surfaceContainerHigh, "surfaceContainerHighest" to cs.surfaceContainerHighest,
                "onSurfaceVariant" to cs.onSurfaceVariant, "outlineVariant" to cs.outlineVariant,
            ).forEach { (name, color) -> SwatchChip(name, color) }
        }

        Section("Cover colour on Media details, for six covers")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val samples = (ui.catalogue.heroes.map { it.media } + ui.catalogue.airing.drop(3).take(3)).filter { it.color != null }
            samples.forEach { media ->
                CoverTheme(media.color) {
                    val c = MaterialTheme.colorScheme
                    Surface(
                        color = c.surface,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.width(200.dp).border(1.dp, c.outlineVariant, MaterialTheme.shapes.large),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Cover(media.coverMedium, media.color, MaterialTheme.shapes.small, Modifier.size(36.dp, 52.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(media.title, style = MaterialTheme.typography.labelLarge, maxLines = 2)
                            }
                            Box(Modifier.size(200.dp, 28.dp).clip(MaterialTheme.shapes.small).background(c.primaryContainer).padding(6.dp)) {
                                Text("Watching · Ep 5 / 12", color = c.onPrimaryContainer, fontSize = 12.sp)
                            }
                            Button(onClick = {}) { Text("+1") }
                            Text("cover ${media.color?.hex()}", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun TokenRow(name: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SwatchChip(name: String, color: Color) {
    Column(Modifier.width(118.dp)) {
        Box(
            Modifier.height(40.dp).width(118.dp).clip(MaterialTheme.shapes.small).background(color)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center,
        ) {
            Text(color.hex(), fontSize = 10.sp, color = if (color.luminance() > 0.5f) Color.Black else Color.White)
        }
        Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

fun Color.hex(): String = "#%06X".format(
    ((red * 255).toInt() shl 16) or ((green * 255).toInt() shl 8) or (blue * 255).toInt(),
)
