// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** A character's page in each of its states, in every window of the form-factor matrix. */
class CharacterScreenshotTest : ScreenshotTest() {

    @Test
    fun info() = capture("CharacterScreen_Info") { CharacterInfoPreview() }

    @Test
    fun infoPureBlack() = capture("CharacterScreen_InfoPureBlack") { CharacterInfoPureBlackPreview() }

    @Test
    fun revealed() = capture("CharacterScreen_Revealed") { CharacterRevealedPreview() }

    @Test
    fun sparse() = capture("CharacterScreen_Sparse") { CharacterSparsePreview() }

    @Test
    fun media() = capture("CharacterScreen_Media") { CharacterMediaPreview() }

    @Test
    fun mediaLoadMoreFailed() =
        capture("CharacterScreen_MediaLoadMoreFailed") { CharacterMediaLoadMoreFailedPreview() }

    @Test
    fun mediaLoading() = capture("CharacterScreen_MediaLoading") { CharacterMediaLoadingPreview() }

    @Test
    fun loading() = capture("CharacterScreen_Loading") { CharacterLoadingPreview() }

    @Test
    fun offline() = capture("CharacterScreen_Offline") { CharacterOfflinePreview() }

    @Test
    fun cardOnly() = capture("CharacterScreen_CardOnly") { CharacterCardOnlyPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
