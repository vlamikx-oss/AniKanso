// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** A studio's page in each of its states, in every window of the form-factor matrix. */
class StudioScreenshotTest : ScreenshotTest() {

    @Test
    fun titles() = capture("StudioScreen_Titles") { StudioPreview() }

    @Test
    fun loadMoreFailed() = capture("StudioScreen_LoadMoreFailed") { StudioLoadMoreFailedPreview() }

    @Test
    fun loading() = capture("StudioScreen_Loading") { StudioLoadingPreview() }

    @Test
    fun offline() = capture("StudioScreen_Offline") { StudioOfflinePreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
