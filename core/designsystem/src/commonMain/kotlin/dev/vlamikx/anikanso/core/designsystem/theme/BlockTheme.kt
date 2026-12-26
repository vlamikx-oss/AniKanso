// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.lerp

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
    return if (color == BlockColor.Primary) {
        heading
    } else {
        heading.copy(
            secondaryContainer = heading.primaryContainer,
            onSecondaryContainer = heading.onPrimaryContainer,
        )
    }
}

/** How much of the block's colour is in its heading in a dark theme. */
private const val DARK_HEADING = 0.28f
