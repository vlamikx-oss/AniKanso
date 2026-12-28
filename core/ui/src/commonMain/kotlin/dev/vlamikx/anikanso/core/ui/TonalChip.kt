// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.clearAndSetSemantics

/**
 * A chip that opens something, in a colour of its own if it [gives something away][isSpoiler]. One that isn't
 * [spoken][isSpoken] has its words for a screen reader in [modifier].
 */
@Composable
fun TonalChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSpoiler: Boolean = false,
    isSpoken: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    SuggestionChip(
        onClick = onClick,
        label = { Text(label, if (isSpoken) Modifier else Modifier.clearAndSetSemantics {}) },
        modifier = modifier.pointerHoverIcon(PointerIcon.Hand),
        shape = MaterialTheme.shapes.small,
        colors = SuggestionChipDefaults.suggestionChipColors(
            containerColor = if (isSpoiler) colors.tertiaryContainer else colors.surfaceContainerHighest,
            labelColor = if (isSpoiler) colors.onTertiaryContainer else colors.onSurfaceVariant,
        ),
        border = null,
    )
}
