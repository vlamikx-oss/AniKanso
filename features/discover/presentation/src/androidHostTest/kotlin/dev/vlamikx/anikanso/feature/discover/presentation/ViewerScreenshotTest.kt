// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** What only a Viewer sees of Discover: the status of their titles, the menus and the filter for their Library. */
class ViewerScreenshotTest : ScreenshotTest() {

    @Test
    fun landing() = capture("DiscoverScreen_Viewer") { DiscoverViewerPreview() }

    @Test
    fun chartStandard() = capture("ChartScreen_Standard_Viewer") { ChartStandardViewerPreview() }

    @Test
    fun chartCompact() = capture("ChartScreen_Compact_Viewer") { ChartCompactViewerPreview() }

    @Test
    fun search() = capture("SearchScreen_Viewer") { SearchViewerPreview() }

    @Test
    fun menus() = capture("ViewerMenus") { ViewerMenusPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
