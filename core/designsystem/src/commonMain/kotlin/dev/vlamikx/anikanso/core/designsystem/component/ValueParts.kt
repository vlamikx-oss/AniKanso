// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth

/**
 * The texts of a value side by side, [spacing] apart. One that doesn't fit goes on the next line, and breaks only when it
 * is wider than a whole line.
 *
 * [LabeledValues] asks how tall a value is before it draws it. `FlowRow` then answers as if every text broke wherever it
 * can, so its last line is lost.
 */
@Composable
internal fun ValueParts(spacing: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier, ValuePartsPolicy(spacing))
}

private data class ValuePartsPolicy(private val spacing: Dp) : MeasurePolicy {

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val parts = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        val lines = inLines(parts.map { IntSize(it.width, it.height) }, constraints.maxWidth, spacing.roundToPx())
        return layout(
            width = constraints.constrainWidth(lines.size.width),
            height = constraints.constrainHeight(lines.size.height),
        ) {
            parts.forEachIndexed { index, part -> part.placeRelative(lines.places[index]) }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.sumOf { it.maxIntrinsicWidth(height) } +
            spacing.roundToPx() * (measurables.size - 1).coerceAtLeast(0)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int {
        val sizes = measurables.map {
            val own = it.maxIntrinsicWidth(Constraints.Infinity).coerceAtMost(width)
            IntSize(own, it.minIntrinsicHeight(own))
        }
        return inLines(sizes, width, spacing.roundToPx()).size.height
    }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        minIntrinsicHeight(measurables, width)
}

private class Lines(val places: List<IntOffset>, val size: IntSize)

/** Where each of [sizes] goes in lines of at most [maxWidth], and how large they are together. */
private fun inLines(sizes: List<IntSize>, maxWidth: Int, spacing: Int): Lines {
    var place = IntOffset.Zero
    var width = 0
    var bottom = 0
    val places = sizes.map { size ->
        if (place.x > 0 && place.x + size.width > maxWidth) place = IntOffset(0, bottom)
        place.also {
            width = maxOf(width, it.x + size.width)
            bottom = maxOf(bottom, it.y + size.height)
            place = it.copy(x = it.x + size.width + spacing)
        }
    }
    return Lines(places, IntSize(width, bottom))
}
