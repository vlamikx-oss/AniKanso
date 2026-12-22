// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews

/**
 * Draws [content] in the colours of a title's cover, whose main colour is [color], in the app's light, dark or Pure
 * black mode (ADR-0074). A null [color] keeps the app's colours. Put it inside [AniKansoTheme], around a whole screen
 * with its own `Scaffold` or `Surface`, which draws the background.
 */
@Composable
fun CoverTheme(color: Color?, content: @Composable () -> Unit) {
    val scheme = if (color == null) MaterialTheme.colorScheme else CoverSchemes.schemeFor(color, LocalThemeTone.current)
    // One call for both, so the content keeps its state when the colour arrives after the first frame.
    MaterialTheme(colorScheme = scheme, content = content)
}

/** The schemes of the covers seen last, for the whole process, so going back to a title doesn't generate its again. */
private val CoverSchemes = CoverSchemeCache()

/**
 * The cover schemes used last, at most [capacity] of them, in memory only (ADR-0077). The one used longest ago makes
 * room for a new one. [generate] makes a scheme that isn't held. Not thread-safe: only composition, which runs on the
 * main thread, reads it.
 */
internal class CoverSchemeCache(
    private val capacity: Int = CAPACITY,
    private val generate: (seed: Color, tone: ThemeTone) -> ColorScheme = { seed, tone ->
        tone.applyTo(seedColorScheme(seed, tone.dark))
    },
) {
    /** In the order of use, the one used last at the end. */
    private val schemes = LinkedHashMap<Key, ColorScheme>()

    fun schemeFor(color: Color, tone: ThemeTone): ColorScheme {
        val key = Key(color, tone)
        val scheme = schemes.remove(key) ?: generate(color, tone)
        schemes[key] = scheme
        if (schemes.size > capacity) schemes.remove(schemes.keys.first())
        return scheme
    }

    private data class Key(val color: Color, val tone: ThemeTone)

    private companion object {
        const val CAPACITY = 32
    }
}

/** The same card in the app's colours, as for a title without a cover colour, and in two covers' colours. */
@FormFactorPreviews
@Composable
internal fun CoverThemePreview() {
    AniKansoPreview {
        Column(Modifier.fillMaxSize()) {
            PreviewCoverColors.forEach { (name, color) ->
                CoverTheme(color) {
                    Surface(Modifier.weight(1f).fillMaxWidth()) { PreviewDetails(name) }
                }
            }
        }
    }
}

private const val PREVIEW_STATUS = "Watching"

private val PreviewCoverColors = listOf(
    "No cover colour" to null,
    "A blue cover" to Color(0xFF1A78BB),
    "An orange cover" to Color(0xFFE4A15D),
)

@Composable
private fun PreviewDetails(title: String) {
    val spacing = AniKansoTheme.spacing
    Column(Modifier.padding(spacing.medium), verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            WrappingRow(Modifier.fillMaxWidth().padding(spacing.medium)) {
                Button(onClick = {}) { Text(PREVIEW_STATUS) }
                FilledTonalButton(onClick = {}) { Text("+1") }
            }
        }
    }
}
