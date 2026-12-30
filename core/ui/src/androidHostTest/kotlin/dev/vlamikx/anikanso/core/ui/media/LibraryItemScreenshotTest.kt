// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The rows of the Library and Home, and the score they show, in every window of the form-factor matrix. */
class LibraryItemScreenshotTest : ScreenshotTest() {

    @Test
    fun standardItem() = captureFormFactors("StandardItem", inspectionMode = true) {
        WithTestCover { StandardItemPreview() }
    }

    @Test
    fun compactItem() = captureFormFactors("CompactItem", inspectionMode = true) {
        WithTestCover { CompactItemPreview() }
    }

    @Test
    fun blockItem() = captureFormFactors("BlockItem", inspectionMode = true) {
        WithTestCover { BlockItemPreview() }
    }

    @Test
    fun entryItem() = captureFormFactors("EntryItem", inspectionMode = true) {
        WithTestCover { EntryItemPreview() }
    }

    @Test
    fun placeholders() = captureFormFactors("LibraryItemPlaceholders") { LibraryItemPlaceholdersPreview() }

    @Test
    fun scoreDisplay() = captureFormFactors("ScoreDisplay") { ScoreDisplayPreview() }
}
