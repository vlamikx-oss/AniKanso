// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res

/** One part of the page, on a card, under its [title] if it has one. */
@Composable
internal fun SectionCard(modifier: Modifier = Modifier, title: String? = null, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(AniKansoTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        ) {
            if (title != null) {
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

/** Chips on as many lines as they need. */
@Composable
internal fun ChipLines(modifier: Modifier = Modifier, chips: @Composable () -> Unit) {
    // The room for a finger around each chip keeps the lines apart.
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) { chips() }
}

/** A chip that opens something, or that changes what is shown here when it is [a toggle][isToggle]. */
@Composable
internal fun TonalChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, isToggle: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    SuggestionChip(
        onClick = onClick,
        label = { Text(label) },
        modifier = modifier.pointerHoverIcon(PointerIcon.Hand),
        shape = MaterialTheme.shapes.small,
        colors = SuggestionChipDefaults.suggestionChipColors(
            containerColor = if (isToggle) colors.secondaryContainer else colors.surfaceContainerHighest,
            labelColor = if (isToggle) colors.onSecondaryContainer else colors.onSurfaceVariant,
        ),
        border = null,
    )
}
