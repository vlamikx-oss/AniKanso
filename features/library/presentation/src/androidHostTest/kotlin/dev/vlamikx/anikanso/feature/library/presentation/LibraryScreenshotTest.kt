// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The Library in each of its states, in every window of the form-factor matrix. */
class LibraryScreenshotTest : ScreenshotTest() {

    @Test
    fun standard() = capture("LibraryScreen") { LibraryScreenPreview() }

    @Test
    fun compact() = capture("LibraryScreen_Compact") { LibraryCompactPreview() }

    @Test
    fun sortMenu() = capture("LibraryScreen_SortMenu") { LibrarySortMenuPreview() }

    @Test
    fun customList() = capture("LibraryScreen_CustomList") { LibraryCustomListPreview() }

    @Test
    fun emptyTab() = capture("LibraryScreen_EmptyTab") { LibraryEmptyTabPreview() }

    @Test
    fun loading() = capture("LibraryScreen_Loading") { LibraryLoadingPreview() }

    @Test
    fun waiting() = capture("LibraryScreen_Waiting") { LibraryWaitingPreview() }

    @Test
    fun failed() = capture("LibraryScreen_Failed") { LibraryFailedPreview() }

    @Test
    fun empty() = capture("LibraryScreen_Empty") { LibraryEmptyPreview() }

    @Test
    fun lapsed() = capture("LibraryScreen_Lapsed") { LibraryLapsedPreview() }

    @Test
    fun changedRows() = capture("LibraryScreen_ChangedRows") { LibraryChangedRowsPreview() }

    @Test
    fun guest() = capture("LibraryScreen_Guest") { LibraryGuestPreview() }

    @Test
    fun searchOpen() = capture("LibrarySearch_Open") { LibrarySearchOpenPreview() }

    @Test
    fun search() = capture("LibrarySearch") { LibrarySearchPreview() }

    @Test
    fun searchFiltered() = capture("LibrarySearch_Filtered") { LibrarySearchFilteredPreview() }

    @Test
    fun searchNoMatch() = capture("LibrarySearch_NoMatch") { LibrarySearchNoMatchPreview() }

    @Test
    fun searchNoFilterMatch() = capture("LibrarySearch_NoFilterMatch") { LibrarySearchNoFilterMatchPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
