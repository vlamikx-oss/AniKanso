// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.runtime.State
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A maximized window shows the screen's bounds, so the shell follows the bounds it had while it floated.
 */
@OptIn(ExperimentalTestApi::class)
class FloatingBoundsTest {

    @Test
    fun followsTheFloatingWindowAndKeepsItsBoundsWhileItIsMaximized() = runComposeUiTest {
        val state = WindowState(position = WindowPosition(100.dp, 100.dp), size = DpSize(800.dp, 600.dp))
        lateinit var floating: State<FloatingBounds>
        setContent { floating = rememberFloatingBounds(state) }
        val moved = FloatingBounds(WindowPosition(300.dp, 200.dp), DpSize(800.dp, 600.dp))

        // The user moves the window.
        state.position = moved.position
        Snapshot.sendApplyNotifications()
        waitUntil(timeoutMillis = 5_000) { floating.value == moved }

        // Then maximizes it.
        state.placement = WindowPlacement.Maximized
        state.position = WindowPosition(0.dp, 0.dp)
        state.size = DpSize(1920.dp, 1080.dp)
        Snapshot.sendApplyNotifications()
        waitForIdle()

        assertEquals(moved, floating.value)
    }
}
