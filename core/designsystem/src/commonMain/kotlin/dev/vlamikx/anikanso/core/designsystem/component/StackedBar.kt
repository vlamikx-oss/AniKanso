// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.designsystem.theme.CoverTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * One part of a [StackedBar], as long as its share of all the counts. The legend has its [label] and its [value], such
 * as "1,204 · 47%", and the [tooltip] says it in words.
 */
@Immutable
data class BarSegment(val label: String, val count: Int, val value: String, val tooltip: String)

/**
 * A chart of how a whole splits into a few parts: one bar, and a legend below it. Hovering, tapping or focusing a segment
 * shows its tooltip. A screen reader reads [name] and every tooltip, and neither the bar nor the legend.
 *
 * A segment has its colour from its place among [segments], and a seventh one has the first one's again. Give one with
 * nothing in it too, with a count of 0: it doesn't show, and the others keep their colours.
 */
@Composable
fun StackedBar(name: String, segments: ImmutableList<BarSegment>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme.segmentColors()
    val shown = segments.mapIndexed { index, segment -> segment to colors[index % colors.size] }
        .filter { (segment, _) -> segment.count > 0 }
    val focus = rememberChartFocus(shown.size)
    Column(
        modifier.fillMaxWidth().chart(chartDescription(name, shown.map { (segment, _) -> segment.tooltip }), focus),
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        // Even a tiny segment can be seen and pointed at.
        val shortest = shown.sumOf { (segment, _) -> segment.count.toLong() } * SHORTEST_SHARE
        Row(horizontalArrangement = Arrangement.spacedBy(SegmentGap)) {
            shown.forEachIndexed { index, (segment, color) ->
                val shape = segmentShape(isFirst = index == 0, isLast = index == shown.lastIndex)
                ChartValue(
                    tooltip = segment.tooltip,
                    shape = shape,
                    modifier = Modifier.weight(maxOf(segment.count.toFloat(), shortest)),
                    focusModifier = focus.place(index),
                ) {
                    Canvas(Modifier.fillMaxWidth().height(BarHeight)) { drawSegment(shape, color) }
                }
            }
        }
        WrappingRow(spacing = AniKansoTheme.spacing.small) {
            shown.forEach { (segment, color) -> LegendChip(segment, color) }
        }
    }
}

@Composable
private fun LegendChip(segment: BarSegment, color: SegmentColor) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.small, color = colors.surfaceContainerHighest) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(10.dp)) { drawSegment(CircleShape, color) }
            // They wrap at the largest font size, and the dot stays.
            Text(segment.label, color = colors.onSurface, style = MaterialTheme.typography.labelLarge)
            Text(segment.value, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** A pale [fill] needs an [edge] to stand out from the card it is on. */
@Immutable
private data class SegmentColor(val fill: Color, val edge: Color = fill)

private fun ColorScheme.segmentColors() = listOf(
    SegmentColor(primary),
    SegmentColor(secondary),
    SegmentColor(tertiary),
    SegmentColor(primaryContainer, edge = primary),
    SegmentColor(secondaryContainer, edge = secondary),
    SegmentColor(tertiaryContainer, edge = tertiary),
)

private fun DrawScope.drawSegment(shape: Shape, color: SegmentColor) {
    val edge = EdgeWidth.toPx()
    drawOutline(shape.createOutline(size, layoutDirection, this), color.edge)
    if (color.fill == color.edge || size.minDimension <= 2 * edge) return
    inset(edge) { drawOutline(shape.createOutline(size, layoutDirection, this), color.fill) }
}

/** Round at the ends of the bar, and nearly square inside it. */
private fun segmentShape(isFirst: Boolean, isLast: Boolean): Shape {
    val end = CornerSize(percent = 50)
    val inside = CornerSize(2.dp)
    val start = if (isFirst) end else inside
    val last = if (isLast) end else inside
    return RoundedCornerShape(topStart = start, topEnd = last, bottomEnd = last, bottomStart = start)
}

private val BarHeight = 20.dp
private val SegmentGap = 2.dp
private val EdgeWidth = 1.dp

/** Of the whole bar. */
private const val SHORTEST_SHARE = 0.01f

/** Six parts, five of which the second is empty, and one, in the app's colours. */
@FormFactorPreviews
@Composable
internal fun StackedBarPreview() {
    AniKansoPreview { PreviewStackedBars() }
}

/** Dark is black here. */
@FormFactorPreviews
@Composable
internal fun StackedBarPureBlackPreview() {
    AniKansoTheme(colorSource = ColorSource.Vermilion, pureBlack = true) { PreviewStackedBars() }
}

/** Both charts in the colours of a cover. */
@FormFactorPreviews
@Composable
internal fun ChartsInCoverColorsPreview() {
    AniKansoPreview {
        CoverTheme(PreviewCover) {
            ChartPreview {
                StackedBar("Statuses", PreviewStatuses)
                VerticalBars(
                    "Scores",
                    persistentListOf(
                        VerticalBar("7", count = 40, "7: 40 people"),
                        VerticalBar("8", count = 90, "8: 90 people"),
                        VerticalBar("9", count = 60, "9: 60 people"),
                    ),
                )
            }
        }
    }
}

@Composable
private fun PreviewStackedBars() {
    ChartPreview {
        StackedBar("Statuses", PreviewStatuses)
        StackedBar(
            "Statuses without Rewatching",
            PreviewStatusesWithoutRewatching,
        )
        StackedBar("Format", persistentListOf(previewSegment("TV", percent = 100)))
    }
}

private fun previewSegment(label: String, percent: Int) =
    BarSegment(label, percent, "$percent · $percent%", "$label: $percent people, $percent%")

private val PreviewStatuses = persistentListOf(
    previewSegment("Watching", 46),
    previewSegment("Rewatching", 5),
    previewSegment("Planning", 17),
    previewSegment("Completed", 21),
    previewSegment("Paused", 7),
    previewSegment("Dropped", 4),
)

private val PreviewStatusesWithoutRewatching = PreviewStatuses.replacingAt(1, previewSegment("Rewatching", 0))

private val PreviewCover = Color(0xFF1A78BB)
