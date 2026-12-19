// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, the owner's question-by-question pass, 2026-12-19). Throwaway. The five score
// controls, each ending in the same × that clears the score. Also how a score reads elsewhere: a star and the value,
// or for Smileys the sentiment icon, never an emoji, which a bare Linux desktop may lack.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.roundToInt

// --- Reading a score ----------------------------------------------------------------------------------------------------

/** The three Smileys, with their words: Disliked · Average · Liked. */
val Faces: List<Pair<ImageVector, String>> = listOf(
    Icons.Rounded.SentimentDissatisfied to "Disliked",
    Icons.Rounded.SentimentNeutral to "Average",
    Icons.Rounded.SentimentSatisfied to "Liked",
)

/** The Smileys bucket of a raw score (AniList's: below 36, below 61, the rest). */
fun faceIndex(raw: Int): Int = when {
    raw < 36 -> 0
    raw < 61 -> 1
    else -> 2
}

/** The score as words, for tooltips and screen readers: "8.5", "3 of 5 stars", "Liked". */
fun scoreSpoken(raw: Int, format: ScoreFormat): String = when (format) {
    ScoreFormat.Point5 -> stars(raw).let { if (it == 1) "1 of 5 stars" else "$it of 5 stars" }
    ScoreFormat.Point3 -> Faces[faceIndex(raw)].second
    else -> scoreIn(raw, format)
}

// The tokens [smiley] and [meanIn] write into strings; [ScoreText] draws them as Material icons.
private val Tokens: Map<String, Pair<ImageVector, String>> = mapOf(
    "🙁" to Faces[0], "😐" to Faces[1], "🙂" to Faces[2], "★" to (Icons.Rounded.Star to "stars"),
)

/** A string with its faces as words, for a tooltip or a screen reader. */
fun String.faceWords(): String = Tokens.entries.filter { it.key != "★" }.fold(this) { s, (k, v) -> s.replace(k, v.second) }

/** Text that draws the faces and ★ as Material icons, the same on every device. */
@Composable
fun ScoreText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    if (Tokens.keys.none { it in text }) return Text(text, modifier, color = color, style = style, textAlign = textAlign, maxLines = maxLines)
    val annotated = buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            val token = Tokens.keys.firstOrNull { text.startsWith(it, i) }
            if (token != null) {
                appendInlineContent(token, Tokens.getValue(token).second)
                i += token.length
            } else {
                append(text[i])
                i++
            }
        }
    }
    val tint = if (color.isSpecified) color else LocalContentColor.current
    val inline = Tokens.mapValues { (_, v) ->
        InlineTextContent(Placeholder(1.25.em, 1.25.em, PlaceholderVerticalAlign.TextCenter)) { Icon(v.first, v.second, tint = tint) }
    }
    Text(annotated, modifier, color = color, style = style, textAlign = textAlign, maxLines = maxLines, inlineContent = inline)
}

/** The Viewer's score where it is a value (rows, the entry card): ★ 8.5, ★ 3, or the Smileys face alone. */
@Composable
fun ScoreValue(raw: Int, style: TextStyle = MaterialTheme.typography.labelLarge, tint: Color = MaterialTheme.colorScheme.primary, iconSize: Dp = 16.dp) {
    val format = Proto.scoreFormat
    val hint = "Your score: ${scoreSpoken(raw, format)}"
    if (format == ScoreFormat.Point3) HintIcon(Faces[faceIndex(raw)].first, hint, tint, iconSize + 4.dp)
    else IconValue(AppIcons.Score.on, scoreIn(raw, format), hint, style, tint, iconSize)
}

// --- The five controls --------------------------------------------------------------------------------------------------

/** The score control for [format]; every one ends in the same ×, shown while a score is set. */
@Composable
fun ScoreControl(format: ScoreFormat, raw: Int, onRaw: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { ScoreInput(format, raw, onRaw) }
        // A fixed slot, so nothing moves when the × comes and goes.
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            if (raw > 0) Hint("Clear score") { IconButton(onClick = { onRaw(0) }) { Icon(Icons.Rounded.Close, "Clear score", Modifier.size(20.dp)) } }
        }
    }
}

@Composable
private fun ScoreInput(format: ScoreFormat, raw: Int, onRaw: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    when (format) {
        // A slider for a rough score; the value beside it takes an exact one, typed.
        ScoreFormat.Point100 -> Row(verticalAlignment = Alignment.CenterVertically) {
            Hint("Type a score, 0–100") {
                OutlinedTextField(
                    value = if (raw == 0) "" else "$raw",
                    onValueChange = { s -> if (s.isEmpty()) onRaw(0) else s.filter(Char::isDigit).take(3).toIntOrNull()?.let { onRaw(it.coerceIn(0, 100)) } },
                    placeholder = { Text("—", Modifier.width(48.dp), textAlign = TextAlign.Center) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                    modifier = Modifier.width(76.dp).protoTextField(),
                )
            }
            Slider(
                value = raw.toFloat(), onValueChange = { onRaw(it.roundToInt()) }, valueRange = 0f..100f,
                modifier = Modifier.weight(1f).padding(start = 12.dp),
            )
        }
        // − and + by a whole point; tenths are typed in the middle.
        ScoreFormat.Point10Decimal -> Row(verticalAlignment = Alignment.CenterVertically) {
            Hint("One point less") {
                FilledTonalIconButton(onClick = { onRaw((raw - 10).coerceAtLeast(0)) }, enabled = raw > 0) { Icon(Icons.Rounded.Remove, "One point less") }
            }
            Hint("Type a score such as 7.3") {
                OutlinedTextField(
                    value = if (raw == 0) "" else scoreIn(raw, format),
                    onValueChange = { s -> s.toDoubleOrNull()?.let { onRaw((it * 10).roundToInt().coerceIn(0, 100)) } ?: run { if (s.isEmpty()) onRaw(0) } },
                    placeholder = { Text("—", Modifier.width(56.dp), textAlign = TextAlign.Center) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                    modifier = Modifier.width(96.dp).padding(horizontal = 8.dp).protoTextField(),
                )
            }
            Hint("One point more") {
                FilledTonalIconButton(onClick = { onRaw(if (raw == 0) 10 else (raw + 10).coerceAtMost(100)) }, enabled = raw < 100) { Icon(Icons.Rounded.Add, "One point more") }
            }
            Text("/ 10", style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
        }
        // A slider with ten stops, the value beside it. With no score the thumb waits at 1, dimmed.
        ScoreFormat.Point10 -> Row(verticalAlignment = Alignment.CenterVertically) {
            Hint(if (raw == 0) "No score" else "Your score: ${raw / 10}") {
                Text(if (raw == 0) "—" else "${raw / 10}", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.width(44.dp))
            }
            Slider(
                value = if (raw == 0) 1f else (raw / 10).toFloat(),
                onValueChange = { onRaw(it.roundToInt().coerceIn(1, 10) * 10) },
                valueRange = 1f..10f, steps = 8,
                colors = if (raw == 0) SliderDefaults.colors(thumbColor = cs.outline, activeTrackColor = cs.surfaceContainerHighest, activeTickColor = cs.outline) else SliderDefaults.colors(),
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
        }
        // Five stars filled up to the pick; each has its tooltip.
        ScoreFormat.Point5 -> Row(verticalAlignment = Alignment.CenterVertically) {
            val value = if (raw == 0) 0 else stars(raw)
            (1..5).forEach { n ->
                val label = if (n == 1) "1 star" else "$n stars"
                Hint(label) {
                    IconButton(onClick = { onRaw(listOf(10, 30, 50, 70, 90)[n - 1]) }, modifier = Modifier.size(48.dp)) {
                        Icon(if (n <= value) Icons.Rounded.Star else Icons.Rounded.StarOutline, label, Modifier.size(36.dp), tint = if (n <= value) cs.primary else cs.onSurfaceVariant)
                    }
                }
            }
        }
        // Three faces; the word is in each tooltip.
        ScoreFormat.Point3 -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val value = if (raw == 0) -1 else faceIndex(raw)
            Faces.forEachIndexed { i, (face, label) ->
                val selected = value == i
                Hint(label) {
                    Surface(
                        onClick = { onRaw(listOf(35, 60, 85)[i]) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) cs.primaryContainer else cs.surfaceContainerHighest,
                        modifier = Modifier.size(64.dp, 52.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(face, label, Modifier.size(32.dp), tint = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
