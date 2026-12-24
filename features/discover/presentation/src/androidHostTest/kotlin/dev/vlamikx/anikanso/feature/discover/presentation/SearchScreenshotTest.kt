// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The search with each kind of result, and what it says instead of results. */
class SearchScreenshotTest : ScreenshotTest() {

    @Test
    fun hint() = capture("SearchScreen_Hint") { SearchHintPreview() }

    @Test
    fun media() = capture("SearchScreen_Media") { SearchMediaPreview() }

    @Test
    fun filtered() = capture("SearchScreen_Filtered") { SearchFilteredPreview() }

    @Test
    fun filteredEmpty() = capture("SearchScreen_FilteredEmpty") { SearchFilteredEmptyPreview() }

    @Test
    fun years() = capture("SearchYearLists") { YearListsPreview() }

    @Test
    fun people() = capture("SearchScreen_People") { SearchPeoplePreview() }

    @Test
    fun studios() = capture("SearchScreen_Studios") { SearchStudiosPreview() }

    @Test
    fun empty() = capture("SearchScreen_Empty") { SearchEmptyPreview() }

    @Test
    fun loading() = capture("SearchScreen_Loading") { SearchLoadingPreview() }

    @Test
    fun waiting() = capture("SearchScreen_Waiting") { SearchWaitingPreview() }

    @Test
    fun offline() = capture("SearchScreen_Offline") { SearchOfflinePreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
