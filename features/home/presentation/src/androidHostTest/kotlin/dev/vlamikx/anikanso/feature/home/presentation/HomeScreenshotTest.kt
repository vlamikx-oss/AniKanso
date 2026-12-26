// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** Home in each of its states, in every window of the form-factor matrix. */
class HomeScreenshotTest : ScreenshotTest() {

    @Test
    fun guest() = capture("HomeScreen_Guest") { HomeGuestPreview() }

    @Test
    fun continued() = capture("HomeScreen") { HomeContinuePreview() }

    @Test
    fun compact() = capture("HomeScreen_Compact") { HomeCompactPreview() }

    @Test
    fun heldRows() = capture("HomeScreen_HeldRows") { HomeHeldRowsPreview() }

    @Test
    fun unfolded() = capture("HomeScreen_Unfolded") { HomeUnfoldedPreview() }

    @Test
    fun oneBlock() = capture("HomeScreen_OneBlock") { HomeOneBlockPreview() }

    @Test
    fun loading() = capture("HomeScreen_Loading") { HomeLoadingPreview() }

    @Test
    fun failed() = capture("HomeScreen_Failed") { HomeFailedPreview() }

    @Test
    fun empty() = capture("HomeScreen_Empty") { HomeEmptyPreview() }

    @Test
    fun caughtUp() = capture("HomeScreen_CaughtUp") { HomeCaughtUpPreview() }

    @Test
    fun lapsed() = capture("HomeScreen_Lapsed") { HomeLapsedPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
