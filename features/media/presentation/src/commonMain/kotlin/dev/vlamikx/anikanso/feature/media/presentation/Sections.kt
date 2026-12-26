// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * One part of the page, on a card, under its [title] if it has one, with an [action] beside that. Once it is no longer
 * [expanded][isExpanded], the page goes back to where the card begins: its end was further down.
 */
@Composable
internal fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    action: @Composable () -> Unit = {},
    isExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth().returnsWhenFolded(isExpanded),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.animateContentSize().padding(AniKansoTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        ) {
            if (title != null) {
                // Large text moves the action below the title.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    action()
                }
            }
            content()
        }
    }
}

@Composable
private fun Modifier.returnsWhenFolded(isExpanded: Boolean): Modifier {
    val place = remember { BringIntoViewRequester() }
    var wasExpanded by remember { mutableStateOf(isExpanded) }
    val bar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + BarHeight
    val barHeight = with(LocalDensity.current) { bar.toPx() }
    LaunchedEffect(isExpanded) {
        // The bar lies over the page, so the card has to stop below it.
        if (wasExpanded && !isExpanded) place.bringIntoView(Rect(0f, -barHeight, 1f, 1f))
        wasExpanded = isExpanded
    }
    return bringIntoViewRequester(place)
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

/** What a [TonalChip] does or is: it opens something, changes what is shown here, or gives something away. */
internal enum class ChipTone { Plain, Toggle, Spoiler }

@Composable
internal fun TonalChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ChipTone = ChipTone.Plain,
) {
    val colors = MaterialTheme.colorScheme
    val (container, text) = when (tone) {
        ChipTone.Plain -> colors.surfaceContainerHighest to colors.onSurfaceVariant
        ChipTone.Toggle -> colors.secondaryContainer to colors.onSecondaryContainer
        ChipTone.Spoiler -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    SuggestionChip(
        onClick = onClick,
        label = { Text(label) },
        modifier = modifier.pointerHoverIcon(PointerIcon.Hand),
        shape = MaterialTheme.shapes.small,
        colors = SuggestionChipDefaults.suggestionChipColors(containerColor = container, labelColor = text),
        border = null,
    )
}
