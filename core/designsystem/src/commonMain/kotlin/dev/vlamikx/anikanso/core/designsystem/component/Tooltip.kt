// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Shows [text] above the one control in [content] while a mouse hovers it, the keyboard focuses it or a finger
 * long-presses it. It names an icon-only control, or the shortcut of a control, for whoever can't guess it.
 *
 * It never replaces the control's own label: an icon keeps its `contentDescription` for a screen reader. Where the
 * tooltip and the label are the same words, use [Hint] or [ControlHint], which set both.
 *
 * In a [ClickableSurface] with a context menu, a finger's long press on [content] shows the tooltip and not the
 * menu.
 */
// `TooltipBox` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tooltip(text: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
        modifier = modifier.claimLongPress(),
        // A focusable tooltip would take the focus from the control it names as soon as the keyboard shows it.
        focusable = false,
        content = content,
    )
}
