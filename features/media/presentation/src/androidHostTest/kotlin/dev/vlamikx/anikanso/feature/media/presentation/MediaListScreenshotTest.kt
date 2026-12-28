// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The whole lists of a title in each of their states, in every window of the form-factor matrix. */
class MediaListScreenshotTest : ScreenshotTest() {

    @Test
    fun characters() = capture("MediaListScreen_Characters") { MediaCharactersPreview() }

    @Test
    fun charactersPureBlack() = capture("MediaListScreen_CharactersPureBlack") { MediaCharactersPureBlackPreview() }

    @Test
    fun charactersLoading() = capture("MediaListScreen_CharactersLoading") { MediaCharactersLoadingPreview() }

    @Test
    fun charactersOffline() = capture("MediaListScreen_CharactersOffline") { MediaCharactersOfflinePreview() }

    @Test
    fun staff() = capture("MediaListScreen_Staff") { MediaStaffPreview() }

    @Test
    fun staffLoadMoreFailed() = capture("MediaListScreen_StaffLoadMoreFailed") { MediaStaffLoadMoreFailedPreview() }

    @Test
    fun relations() = capture("MediaListScreen_Relations") { MediaRelationsPreview() }

    @Test
    fun relationsLoading() = capture("MediaListScreen_RelationsLoading") { MediaRelationsLoadingPreview() }

    @Test
    fun recommendations() = capture("MediaListScreen_Recommendations") { MediaRecommendationsPreview() }

    @Test
    fun recommendationsEmpty() = capture("MediaListScreen_RecommendationsEmpty") { MediaRecommendationsEmptyPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
