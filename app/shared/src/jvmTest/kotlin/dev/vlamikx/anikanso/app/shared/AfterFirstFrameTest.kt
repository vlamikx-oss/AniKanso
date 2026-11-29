// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The packaged app's smoke test exits from [AfterFirstFrame], so it must wait until the first frame is done and run
 * once. Whether a real window draws is up to `scripts/ci/desktop-smoke.sh`, on the packaged app.
 */
@OptIn(ExperimentalTestApi::class)
class AfterFirstFrameTest {

    @Test
    fun runsOnceTheFrameAfterTheFirstHasStarted() = runComposeUiTest {
        mainClock.autoAdvance = false
        var runs = 0
        setContent { AfterFirstFrame { runs++ } }
        waitForIdle()
        assertEquals(0, runs, "ran before any frame")

        advanceOneFrame()
        assertEquals(0, runs, "ran during the first frame, before it was drawn")

        advanceOneFrame()
        assertEquals(1, runs)

        repeat(times = 3) { advanceOneFrame() }
        assertEquals(1, runs, "ran more than once")
    }

    private fun ComposeUiTest.advanceOneFrame() {
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }
}
