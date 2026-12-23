// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** Discover's landing in each of its states, in every window of the form-factor matrix. */
class DiscoverScreenshotTest : ScreenshotTest() {

    @Test
    fun loaded() = capture("DiscoverScreen") { DiscoverScreenPreview() }

    @Test
    fun manga() = capture("DiscoverScreen_Manga") { DiscoverMangaPreview() }

    @Test
    fun loading() = capture("DiscoverScreen_Loading") { DiscoverLoadingPreview() }

    @Test
    fun waiting() = capture("DiscoverScreen_Waiting") { DiscoverWaitingPreview() }

    @Test
    fun offline() = capture("DiscoverScreen_Offline") { DiscoverOfflinePreview() }

    @Test
    fun notAnswering() = capture("DiscoverScreen_NotAnswering") { DiscoverNotAnsweringPreview() }

    @Test
    fun failed() = capture("DiscoverScreen_Failed") { DiscoverFailedPreview() }

    @Test
    fun refreshFailed() = capture("DiscoverScreen_RefreshFailed") { DiscoverRefreshFailedPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
