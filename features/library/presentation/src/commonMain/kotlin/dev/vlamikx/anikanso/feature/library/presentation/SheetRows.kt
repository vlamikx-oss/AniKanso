// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.Hint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

// What the rows of the edit sheet share.

/** The icon that leads a row, and what it stands for in a [hint]. */
@Composable
internal fun RowIcon(icon: AppIcons, hint: String, modifier: Modifier = Modifier) {
    Hint(hint, modifier) {
        Icon(
            painter = icon.painter(filled = true),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Two fields side by side, each half of the row, or by their widths where a half is too narrow for one. The [gap] between
 * them narrows before that. Where they still don't fit, the second is [rowGap] under the first. The widths are what a
 * field needs at most, so that an edit never moves it.
 */
@Composable
internal fun PairedFields(
    firstWidth: Dp,
    secondWidth: Dp,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = AniKansoTheme.spacing.small,
    rowGap: Dp = 0.dp,
) {
    // One layout for both ways, so that a field keeps its focus and its text when the window's width changes.
    Layout(
        contents = listOf(first, second),
        modifier = modifier.fillMaxWidth(),
    ) { (firsts, seconds), constraints ->
        val width = constraints.maxWidth
        val left = width - firstWidth.roundToPx() - secondWidth.roundToPx()
        val between = minOf(gap.roundToPx(), left)
        val half = (width - between) / 2
        val firstTakes = when {
            left < 0 -> width
            max(firstWidth, secondWidth).roundToPx() <= half -> half
            else -> firstWidth.roundToPx() + (left - between) / 2
        }
        val secondTakes = if (left < 0) width else width - between - firstTakes
        val start = firsts.map { it.measure(Constraints(minWidth = firstTakes, maxWidth = firstTakes)) }
        val end = seconds.map { it.measure(Constraints(minWidth = secondTakes, maxWidth = secondTakes)) }
        val startHeight = start.maxOfOrNull { it.height } ?: 0
        val endHeight = end.maxOfOrNull { it.height } ?: 0
        val endTop = if (left < 0 && end.isNotEmpty()) startHeight + rowGap.roundToPx() else 0
        layout(width, maxOf(startHeight, endTop + endHeight)) {
            start.forEach { it.placeRelative(0, 0) }
            end.forEach { it.placeRelative(width - secondTakes, endTop) }
        }
    }
}

/** A − or + beside a number. */
@Composable
internal fun StepButton(
    icon: AppIcons,
    hint: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ControlHint(hint, modifier) { label ->
        FilledTonalIconButton(onClick, label.pointerHoverIcon(PointerIcon.Hand), enabled) {
            Icon(icon.painter(), contentDescription = null)
        }
    }
}

/** The × that empties a field, and goes away with what was in it. */
@Composable
internal fun ClearButton(hint: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    ControlHint(hint, modifier) { label ->
        IconButton(
            onClick = {
                // The keyboard goes on from the control before it.
                if (focused) focus.moveFocus(FocusDirection.Previous)
                onClick()
            },
            modifier = label.onFocusChanged { focused = it.isFocused }.pointerHoverIcon(PointerIcon.Hand),
        ) {
            Icon(AppIcons.Clear.painter(), contentDescription = null)
        }
    }
}

/** The space beside the rows of an entry's fields. The last control of a row has some of its own. */
internal val RowStartPadding = 20.dp
internal val RowEndPadding = 20.dp
internal val ControlEndPadding = 16.dp

/** The icons of the sheet's rows, and the gap after them. */
internal val IconColumn = 40.dp
