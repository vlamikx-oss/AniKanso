// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** Characters, staff and studios, in every window of the form-factor matrix. */
class PersonTileScreenshotTest : ScreenshotTest() {

    @Test
    fun personTile() = captureFormFactors("PersonTile", inspectionMode = true) {
        WithTestCover { PersonTilePreview() }
    }

    /** In a row, with what they are to a title. */
    @Test
    fun personPoster() = captureFormFactors("PersonPoster", inspectionMode = true) {
        WithTestCover { PersonPosterPreview() }
    }

    /** On a card of a list, with the voice actor. */
    @Test
    fun personItem() = captureFormFactors("PersonItem", inspectionMode = true) {
        WithTestCover { PersonItemPreview() }
    }
}
