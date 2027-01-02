// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** Favourites in each of its states, in every window of the form-factor matrix. */
class FavouritesScreenshotTest : ScreenshotTest() {

    @Test
    fun loaded() = capture("FavouritesScreen") { FavouritesScreenPreview() }

    @Test
    fun characters() = capture("FavouritesScreen_Characters") { FavouritesCharactersPreview() }

    @Test
    fun studios() = capture("FavouritesScreen_Studios") { FavouritesStudiosPreview() }

    @Test
    fun editOrder() = capture("FavouritesScreen_EditOrder") { FavouritesEditOrderPreview() }

    @Test
    fun editOrderLoading() = capture("FavouritesScreen_EditOrderLoading") { FavouritesEditOrderLoadingPreview() }

    @Test
    fun editOrderOffline() = capture("FavouritesScreen_EditOrderOffline") { FavouritesEditOrderOfflinePreview() }

    @Test
    fun loading() = capture("FavouritesScreen_Loading") { FavouritesLoadingPreview() }

    @Test
    fun empty() = capture("FavouritesScreen_Empty") { FavouritesEmptyPreview() }

    @Test
    fun failed() = capture("FavouritesScreen_Failed") { FavouritesFailedPreview() }

    @Test
    fun lapsed() = capture("FavouritesScreen_Lapsed") { FavouritesLapsedPreview() }

    @Test
    fun loadMoreFailed() = capture("FavouritesScreen_LoadMoreFailed") { FavouritesLoadMoreFailedPreview() }

    @Test
    fun guest() = capture("FavouritesScreen_Guest") { FavouritesGuestPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
