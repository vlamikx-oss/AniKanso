// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The parts of a screen that searches, in every window of the form-factor matrix. */
class SearchScreenshotTest : ScreenshotTest() {

    @Test
    fun searchField() = captureFormFactors("SearchField") { SearchFieldPreview() }

    @Test
    fun choiceChips() = captureFormFactors("ChoiceChips") { ChoiceChipsPreview() }

    @Test
    fun filterChips() = captureFormFactors("FilterChips") { FilterChipsPreview() }

    @Test
    fun filterMenus() = captureFormFactors("FilterMenus") { FilterMenusPreview() }

    @Test
    fun years() = captureFormFactors("YearFilter_Years") { YearListsPreview() }
}
