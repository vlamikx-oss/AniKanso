// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** A staff member's page in each of its states, in every window of the form-factor matrix. */
class StaffScreenshotTest : ScreenshotTest() {

    @Test
    fun info() = capture("StaffScreen_Info") { StaffInfoPreview() }

    @Test
    fun sparse() = capture("StaffScreen_Sparse") { StaffSparsePreview() }

    @Test
    fun media() = capture("StaffScreen_Media") { StaffMediaPreview() }

    @Test
    fun characters() = capture("StaffScreen_Characters") { StaffCharactersPreview() }

    @Test
    fun charactersLoadMoreFailed() = capture("StaffScreen_CharactersLoadMoreFailed") {
        StaffCharactersLoadMoreFailedPreview()
    }

    @Test
    fun charactersLoading() = capture("StaffScreen_CharactersLoading") { StaffCharactersLoadingPreview() }

    @Test
    fun loading() = capture("StaffScreen_Loading") { StaffLoadingPreview() }

    @Test
    fun cardOnly() = capture("StaffScreen_CardOnly") { StaffCardOnlyPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
