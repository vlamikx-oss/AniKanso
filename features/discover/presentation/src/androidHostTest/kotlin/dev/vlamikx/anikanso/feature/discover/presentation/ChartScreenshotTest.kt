// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The screen of a Chart: both list layouts, with and without ranks, and what it says instead of titles. */
class ChartScreenshotTest : ScreenshotTest() {

    @Test
    fun standard() = capture("ChartScreen_Standard") { ChartStandardPreview() }

    @Test
    fun standardRanked() = capture("ChartScreen_Standard_Ranked") { ChartStandardRankedPreview() }

    @Test
    fun compact() = capture("ChartScreen_Compact") { ChartCompactPreview() }

    @Test
    fun compactRanked() = capture("ChartScreen_Compact_Ranked") { ChartCompactRankedPreview() }

    @Test
    fun loading() = capture("ChartScreen_Loading") { ChartLoadingPreview() }

    @Test
    fun offline() = capture("ChartScreen_Offline") { ChartOfflinePreview() }

    @Test
    fun loadMoreFailed() = capture("ChartScreen_LoadMoreFailed") { ChartLoadMoreFailedPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
