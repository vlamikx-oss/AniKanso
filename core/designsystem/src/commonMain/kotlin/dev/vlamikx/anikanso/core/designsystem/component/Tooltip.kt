// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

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
    Tooltip(text, rememberTooltipState(), modifier, content)
}

/**
 * The same for a value that isn't a control and has nothing else to say, such as a bar of a chart: a tap or a click shows
 * it as well. [content] isn't a control, as its own click would come first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TappableTooltip(text: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberTooltipState()
    val scope = rememberCoroutineScope()
    val taps = Modifier.pointerInput(state) { detectTapGestures { scope.launch { state.show() } } }
    Tooltip(text, state, modifier.then(taps), content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Tooltip(text: String, state: TooltipState, modifier: Modifier, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(text) } },
        state = state,
        modifier = modifier.claimLongPress(),
        // A focusable tooltip would take the focus from the control it names as soon as the keyboard shows it.
        focusable = false,
        content = content,
    )
}
