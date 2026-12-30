// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * One bar of [VerticalBars], [count] high. Its [label] is below it, or its [icon] in place of that. The [tooltip] has the
 * whole value, such as "8.5: 1,204 people".
 */
@Immutable
data class VerticalBar(val label: String, val count: Int, val tooltip: String, val icon: AppIcons? = null)

/**
 * A chart of how a number spreads over a few values, in the primary colour. Hovering, tapping or focusing a bar shows its
 * tooltip. A screen reader reads [name] and every tooltip, and not the bars.
 *
 * The bars share the width. Where their labels need more, as with large text or many years, the chart scrolls sideways.
 * One that [startsAtEnd] shows its last bars first then, such as the latest years, and the Tab key stops there.
 */
@Composable
fun VerticalBars(
    name: String,
    bars: ImmutableList<VerticalBar>,
    modifier: Modifier = Modifier,
    startsAtEnd: Boolean = false,
) {
    val focus = rememberChartFocus(bars.size, startsAtEnd)
    val labelStyle = MaterialTheme.typography.labelSmall
    val highest = bars.maxOfOrNull { it.count } ?: 0
    BoxWithConstraints(
        modifier.fillMaxWidth().chart(chartDescription(name, bars.map { it.tooltip }), focus),
    ) {
        val labelWidth = widestLabel(bars, labelStyle) + AniKansoTheme.spacing.extraSmall
        val barWidth = maxOf(labelWidth, maxWidth / maxOf(bars.size, 1))
        Row(Modifier.horizontalScroll(rememberScrollState(if (startsAtEnd) Int.MAX_VALUE else 0))) {
            bars.forEachIndexed { index, bar ->
                ChartValue(
                    tooltip = bar.tooltip,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.width(barWidth),
                    focusModifier = focus.place(index),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Bar(share = if (highest == 0) 0f else bar.count / highest.toFloat())
                        BarLabel(bar, labelStyle)
                    }
                }
            }
        }
    }
}

/** A bar on the floor of the chart, [share] of its height. Even a small one can be seen, but not one of nothing. */
@Composable
private fun Bar(share: Float) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(BarsHeight)) {
        if (share <= 0f) return@Canvas
        val width = minOf(size.width * BAR_SHARE_OF_PLACE, WidestBar.toPx())
        val height = maxOf(size.height * share, LowestBar.toPx())
        inset(
            left = (size.width - width) / 2,
            top = size.height - height,
            right = (size.width - width) / 2,
            bottom = 0f,
        ) {
            drawOutline(BarShape.createOutline(size, layoutDirection, this), color)
        }
    }
}

@Composable
private fun BarLabel(bar: VerticalBar, style: TextStyle) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.padding(vertical = AniKansoTheme.spacing.extraSmall)) {
        if (bar.icon == null) {
            Text(bar.label, color = color, style = style, maxLines = 1, softWrap = false)
        } else {
            Icon(bar.icon.painter(), contentDescription = null, Modifier.size(iconSize(style)), tint = color)
        }
    }
}

/** A line of text in height, so that it grows with the font size the user picked. */
@Composable
@ReadOnlyComposable
private fun iconSize(style: TextStyle): Dp = with(LocalDensity.current) { style.lineHeight.toDp() }

@Composable
private fun widestLabel(bars: List<VerticalBar>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val widest = remember(bars, style, measurer) {
        bars.filter { it.icon == null }.maxOfOrNull { measurer.measure(it.label, style, maxLines = 1).size.width } ?: 0
    }
    val text = with(LocalDensity.current) { widest.toDp() }
    return if (bars.any { it.icon != null }) maxOf(text, iconSize(style)) else text
}

private val BarsHeight = 128.dp
private val WidestBar = 36.dp
private val LowestBar = 2.dp
private val BarShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)

/** The rest of a bar's place is the gap to the next one. */
private const val BAR_SHARE_OF_PLACE = 0.62f

/** Many bars, a few, and icons for labels, in the app's colours. */
@FormFactorPreviews
@Composable
internal fun VerticalBarsPreview() {
    AniKansoPreview { PreviewBars() }
}

/** Dark is black here. */
@FormFactorPreviews
@Composable
internal fun VerticalBarsPureBlackPreview() {
    AniKansoTheme(colorSource = ColorSource.Vermilion, pureBlack = true) { PreviewBars() }
}

@Composable
private fun PreviewBars() {
    ChartPreview {
        VerticalBars("Scores out of 100", PreviewScores)
        VerticalBars("Length", PreviewLengths)
        VerticalBars("Smileys", PreviewSmileys)
    }
}

private val PreviewScores = listOf(812, 240, 610, 1_480, 4_020, 9_350, 24_800, 41_200, 38_700, 19_900)
    .mapIndexed { index, count -> VerticalBar("${(index + 1) * 10}", count, "${(index + 1) * 10}: $count people") }
    .toImmutableList()

private val PreviewLengths = persistentListOf(
    VerticalBar("1", 4, "1: 4 titles"),
    VerticalBar("7–16", 20, "7–16: 20 titles"),
    VerticalBar("17–28", 10, "17–28: 10 titles"),
    VerticalBar("101+", 8, "101+: 8 titles"),
)

private val PreviewSmileys = persistentListOf(
    VerticalBar("Disliked", 3, "Disliked: 3 people", AppIcons.Disliked),
    VerticalBar("Average", 12, "Average: 12 people", AppIcons.Average),
    VerticalBar("Liked", 40, "Liked: 40 people", AppIcons.Liked),
)

@Composable
internal fun ChartPreview(charts: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        CenteredPane(Modifier.verticalScroll(rememberScrollState())) {
            Column(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.large),
            ) { charts() }
        }
    }
}
