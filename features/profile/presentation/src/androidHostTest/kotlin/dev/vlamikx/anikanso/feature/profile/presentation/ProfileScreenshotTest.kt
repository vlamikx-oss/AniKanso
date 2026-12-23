// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** Profile in each of its states, in every window of the form-factor matrix. */
class ProfileScreenshotTest : ScreenshotTest() {

    @Test
    fun loaded() = capture("ProfileScreen") { ProfileScreenPreview() }

    @Test
    fun smileys() = capture("ProfileScreen_Smileys") { ProfileSmileysPreview() }

    @Test
    fun loading() = capture("ProfileScreen_Loading") { ProfileLoadingPreview() }

    @Test
    fun empty() = capture("ProfileScreen_Empty") { ProfileEmptyPreview() }

    @Test
    fun failed() = capture("ProfileScreen_Failed") { ProfileFailedPreview() }

    @Test
    fun lapsed() = capture("ProfileScreen_Lapsed") { ProfileLapsedPreview() }

    @Test
    fun lapsedWithoutStats() = capture("ProfileScreen_LapsedWithoutStats") { ProfileLapsedWithoutStatsPreview() }

    @Test
    fun guest() = capture("ProfileScreen_Guest") { ProfileGuestPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
