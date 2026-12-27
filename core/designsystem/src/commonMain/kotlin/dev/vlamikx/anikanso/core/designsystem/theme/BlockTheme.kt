// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews

/** The colour that a block of content has in its heading, its buttons and its progress. */
enum class BlockColor { Primary, Tertiary }

/**
 * Draws [content] in the scheme's first or third colour, so that two blocks on one screen, such as the anime and the
 * manga, differ at a glance. Never by the colour alone: give each its own icon and words too.
 *
 * `primaryContainer` is the ground of the block's heading. In a dark theme that is quieter than the scheme's own.
 */
@Composable
fun BlockTheme(color: BlockColor, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalThemeTone.current.dark
    MaterialTheme(colorScheme = remember(scheme, color, dark) { scheme.of(color, dark) }, content = content)
}

private fun ColorScheme.of(color: BlockColor, dark: Boolean): ColorScheme {
    val colored = when (color) {
        BlockColor.Primary -> this

        BlockColor.Tertiary -> copy(
            primary = tertiary,
            onPrimary = onTertiary,
            primaryContainer = tertiaryContainer,
            onPrimaryContainer = onTertiaryContainer,
        )
    }
    val heading = if (dark) {
        colored.copy(
            primaryContainer = lerp(surface, colored.primary, DARK_HEADING),
            onPrimaryContainer = colored.primary,
        )
    } else {
        colored
    }
    return when (color) {
        // A mark in the third colour would look like it belongs to the other block.
        BlockColor.Primary -> heading.copy(tertiary = primary, onTertiary = onPrimary)

        BlockColor.Tertiary -> heading.copy(
            secondaryContainer = heading.primaryContainer,
            onSecondaryContainer = heading.onPrimaryContainer,
        )
    }
}

/** How much of the block's colour is in its heading in a dark theme. */
private const val DARK_HEADING = 0.28f

/** A heading, a button and a mark in each colour. */
@FormFactorPreviews
@Composable
internal fun BlockThemePreview() {
    AniKansoPreview {
        Column(Modifier.fillMaxSize()) {
            BlockColor.entries.forEach { color ->
                BlockTheme(color) {
                    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(color.name, Modifier.padding(AniKansoTheme.spacing.medium))
                    }
                    Row(
                        modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalButton(onClick = {}) { Text("+1") }
                        Text(color.name, color = MaterialTheme.colorScheme.primary)
                        Icon(
                            AppIcons.CaughtUp.painter(),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }
    }
}
