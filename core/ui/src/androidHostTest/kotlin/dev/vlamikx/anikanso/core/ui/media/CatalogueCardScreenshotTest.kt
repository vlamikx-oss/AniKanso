// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The card of the catalogue's lists in both list layouts, and the tile that leads to one. */
class CatalogueCardScreenshotTest : ScreenshotTest() {

    @Test
    fun standard() = captureFormFactors("CatalogueCard_Standard", inspectionMode = true) {
        WithTestCover { StandardCatalogueCardPreview() }
    }

    @Test
    fun compact() = captureFormFactors("CatalogueCard_Compact", inspectionMode = true) {
        WithTestCover { CompactCatalogueCardPreview() }
    }

    @Test
    fun seeAll() = captureFormFactors("SeeAllTile", inspectionMode = true) {
        WithTestCover { SeeAllTilePreview() }
    }
}
