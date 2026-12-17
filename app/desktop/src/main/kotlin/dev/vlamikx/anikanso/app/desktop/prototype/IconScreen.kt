// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.decodeToSvgPainter
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

private val conceptNames = mapOf(
    1 to "Progress ensō — the brush stroke over three quarters of a faint track, on the brand colour",
    2 to "Sumi ensō — ink on washi, an open ring with dry bristles and a vermilion seal in its gap",
    3 to "Ensō and play — a bold white ring around a play mark, on a poster gradient",
)

private fun conceptFor(variant: Variant) = if (variant == Variant.F) 2 else variant.ordinal + 1

@Composable
private fun svg(name: String): Painter {
    val density = LocalDensity.current
    return remember(name, density) {
        val bytes = Thread.currentThread().contextClassLoader.getResource("prototype/icons/$name")!!.readBytes()
        bytes.decodeToSvgPainter(density)
    }
}

/** A superellipse, close to the squircle mask some launchers use. */
private val Squircle: Shape = GenericShape { size, _ ->
    val n = 4.0
    val a = size.width / 2
    val b = size.height / 2
    for (i in 0..120) {
        val t = 2 * Math.PI * i / 120
        val c = cos(t)
        val s = sin(t)
        val x = a + a * sign(c) * abs(c).pow(2 / n)
        val y = b + b * sign(s) * abs(s).pow(2 / n)
        if (i == 0) moveTo(x.toFloat(), y.toFloat()) else lineTo(x.toFloat(), y.toFloat())
    }
    close()
}

/** Android's adaptive icon: the 108 dp layers, cut by the launcher's mask to their middle 72 dp. */
@Composable
private fun AdaptiveIcon(concept: Int, size: Dp, shape: Shape, monochrome: Color? = null, themedBackground: Color? = null) {
    Box(Modifier.size(size).clip(shape), contentAlignment = Alignment.Center) {
        val layer = Modifier.requiredSize(size * 1.5f)
        if (monochrome != null) {
            Box(layer.background(themedBackground ?: Color.DarkGray))
            Image(svg("icon$concept-monochrome.svg"), null, layer, colorFilter = ColorFilter.tint(monochrome))
        } else {
            Image(svg("icon$concept-background.svg"), null, layer)
            Image(svg("icon$concept-foreground.svg"), null, layer)
        }
    }
}

@Composable
fun IconScreen(variant: Variant) {
    val concept = conceptFor(variant)
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).padding(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text("Launcher icon · concept $concept", style = MaterialTheme.typography.headlineSmall)
        Text(conceptNames.getValue(concept), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)

        Caption("Android launchers (the mask is the launcher's)")
        Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFF4A5A6E)).padding(20.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf("Circle" to CircleShape, "Squircle" to Squircle, "Rounded square" to RoundedCornerShape(22)).forEach { (label, shape) ->
                    Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        AdaptiveIcon(concept, 64.dp, shape)
                        Spacer(Modifier.height(6.dp))
                        Text("AniKanso", color = Color.White, fontSize = 12.sp)
                        Text(label, color = Color(0xFFB8C4D2), fontSize = 10.sp)
                    }
                }
                Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AdaptiveIcon(concept, 64.dp, CircleShape, monochrome = Color(0xFF1F3A5F), themedBackground = Color(0xFFD3E4FF))
                    Spacer(Modifier.height(6.dp))
                    Text("AniKanso", color = Color.White, fontSize = 12.sp)
                    Text("Themed (monochrome)", color = Color(0xFFB8C4D2), fontSize = 10.sp)
                }
                Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AdaptiveIcon(concept, 64.dp, CircleShape, monochrome = Color(0xFFFFDBCF), themedBackground = Color(0xFF5C2D1F))
                    Spacer(Modifier.height(6.dp))
                    Text("AniKanso", color = Color.White, fontSize = 12.sp)
                    Text("Themed, dark", color = Color(0xFFB8C4D2), fontSize = 10.sp)
                }
            }
        }

        Caption("The layers: 108 dp, the dashed circle is the 66 dp safe zone")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("background", "foreground", "monochrome").forEach { layer ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(144.dp).border(1.dp, cs.outlineVariant).background(Color(0x11000000)), contentAlignment = Alignment.Center) {
                        Image(svg("icon$concept-$layer.svg"), null, Modifier.size(144.dp))
                        Box(Modifier.size(144.dp * 66f / 108f).border(1.dp, Color(0xAA00BCD4), CircleShape))
                        Box(Modifier.size(144.dp * 72f / 108f).border(1.dp, Color(0x55FF9800)))
                    }
                    Text(layer, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Caption("Desktop: one SVG, the visible 72 dp as a rounded tile (window, dock, launcher, taskbar sizes)")
        listOf(Color(0xFFF6F5F4), Color(0xFF242424)).forEach { panel ->
            FlowRow(
                Modifier.clip(RoundedCornerShape(12.dp)).background(panel).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                itemVerticalAlignment = Alignment.Bottom,
            ) {
                listOf(128.dp, 64.dp, 48.dp, 32.dp, 24.dp, 16.dp).forEach { s ->
                    Image(svg("icon$concept-desktop.svg"), null, Modifier.size(s))
                }
            }
        }

        Caption("All three concepts (the floating bar spotlights one per variant)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            (1..3).forEach { n ->
                Column(
                    Modifier.clip(RoundedCornerShape(12.dp))
                        .background(if (n == concept) cs.secondaryContainer else Color.Transparent)
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AdaptiveIcon(n, 72.dp, CircleShape)
                    Spacer(Modifier.height(6.dp))
                    Text("Concept $n · ${Variant.entries[n - 1].label}${if (n == 2) " · the pick" else ""}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
}
