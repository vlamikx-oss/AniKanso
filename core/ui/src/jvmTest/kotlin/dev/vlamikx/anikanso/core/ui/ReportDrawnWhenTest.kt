// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The packaged app's smoke test exits on this report, so it must wait until the frame is done and come once. Whether a
 * real window draws is up to `scripts/ci/desktop-smoke.sh`, on the packaged app.
 */
@OptIn(ExperimentalTestApi::class)
class ReportDrawnWhenTest {

    @Test
    fun reportsOnceTheFrameWithTheFirstStateIsDrawn() = runComposeUiTest {
        mainClock.autoAdvance = false
        var ready by mutableStateOf(false)
        var reports = 0
        setContent {
            CompositionLocalProvider(LocalOnDrawn provides { reports++ }) { ReportDrawnWhen { ready } }
        }
        repeat(times = 3) { advanceOneFrame() }
        assertEquals(0, reports, "reported before the screen was ready")

        ready = true
        waitForIdle()
        assertEquals(0, reports, "reported before any frame")

        advanceOneFrame()
        assertEquals(0, reports, "reported during the frame, before it was drawn")

        repeat(times = 5) { advanceOneFrame() }
        assertEquals(1, reports)
    }

    private fun ComposeUiTest.advanceOneFrame() {
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }
}
