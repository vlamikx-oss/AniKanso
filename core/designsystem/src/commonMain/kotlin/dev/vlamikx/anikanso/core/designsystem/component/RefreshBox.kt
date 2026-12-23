// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Pulling the scrolling [content] down past its top asks for [onRefresh], and an icon turns while it is [refreshing].
 *
 * This is Material's `PullToRefreshBox`, but only a finger pulls it. Material's takes a turn of the mouse wheel that
 * goes past the top for a pull too. A wheel is never let go of, so its icon would stay there. With a mouse and a
 * keyboard, the shortcut refreshes.
 */
@OptIn(ExperimentalMaterial3Api::class) // `PullToRefreshBox`. Every opt-in is allowed where an API needs it (ADR-0014).
@Composable
fun RefreshBox(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    PullToRefreshBox(refreshing, onRefresh, modifier) {
        val wheel = remember { WheelOverscroll() }
        Box(
            Modifier
                .nestedScroll(wheel)
                .pointerInput(wheel) {
                    awaitPointerEventScope {
                        while (true) wheel.onPointerEvent(awaitPointerEvent(PointerEventPass.Initial).type)
                    }
                },
        ) { content() }
    }
}

/**
 * Takes what is left of a turn of the wheel at the end of the content, so that nothing around it does. Nested scrolling
 * doesn't tell a wheel from a finger. The content goes on scrolling for a moment after the wheel's event, so the wheel
 * counts until something is pressed.
 */
private class WheelOverscroll : NestedScrollConnection {
    private var turning = false

    fun onPointerEvent(type: PointerEventType) {
        when (type) {
            PointerEventType.Scroll -> turning = true
            PointerEventType.Press -> turning = false
        }
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (turning) available else Offset.Zero
}
