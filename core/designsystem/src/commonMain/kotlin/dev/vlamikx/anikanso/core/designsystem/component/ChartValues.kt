// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.LayoutDirection
import dev.vlamikx.anikanso.core.designsystem.theme.StateLayer

// What the bars of `VerticalBars` and the segments of `StackedBar` have in common.

/**
 * The one value of a chart that the Tab key stops at. The arrow keys go on to the others, so that a chart with many
 * values is one stop on the way through a page.
 */
@Stable
internal class ChartFocus(size: Int, startsAtEnd: Boolean) {
    private val values = List(size) { FocusRequester() }
    private var current by mutableIntStateOf(if (startsAtEnd) size - 1 else 0)

    fun place(index: Int): Modifier =
        Modifier.focusRequester(values[index]).focusProperties { canFocus = index == current }

    /** False at the end, where the key is for whatever is around the chart. */
    fun move(by: Int): Boolean {
        val next = current + by
        if (next !in values.indices) return false
        current = next
        return values[next].requestFocus()
    }
}

@Composable
internal fun rememberChartFocus(size: Int, startsAtEnd: Boolean = false): ChartFocus =
    remember(size, startsAtEnd) { ChartFocus(size, startsAtEnd) }

/** A chart whose values the arrow keys go through, and which a screen reader reads as [description] and nothing else. */
@Composable
internal fun Modifier.chart(description: String, focus: ChartFocus): Modifier {
    val forward = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    return onKeyEvent { event ->
        val by = when (event.key) {
            Key.DirectionRight -> forward
            Key.DirectionLeft -> -forward
            else -> return@onKeyEvent false
        }
        event.type == KeyEventType.KeyDown && focus.move(by)
    }.clearAndSetSemantics { contentDescription = description }
}

/** What a screen reader says of a chart called [name]: each of its values as its tooltip says it. */
internal fun chartDescription(name: String, tooltips: List<String>): String = "$name: ${tooltips.joinToString("; ")}"

/**
 * One value of a chart in [content], which hovering it, a tap or the keyboard explains with [tooltip]. The whole [shape]
 * of it is tinted meanwhile, over what is behind [content].
 */
@Composable
internal fun ChartValue(
    tooltip: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    focusModifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val isHovered by interactions.collectIsHoveredAsState()
    val isFocused by interactions.collectIsFocusedAsState()
    val tint = when {
        isFocused -> MaterialTheme.colorScheme.onSurface.copy(alpha = StateLayer.FOCUSED_ALPHA)
        isHovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = StateLayer.HOVERED_ALPHA)
        else -> Color.Transparent
    }
    // `TooltipBox` gives its modifier to a box inside its own, where a row wouldn't see a weight.
    Box(modifier) {
        TappableTooltip(tooltip) {
            Box(
                Modifier
                    .then(focusModifier)
                    .hoverable(interactions)
                    .focusable(interactionSource = interactions)
                    .background(tint, shape),
            ) { content() }
        }
    }
}
