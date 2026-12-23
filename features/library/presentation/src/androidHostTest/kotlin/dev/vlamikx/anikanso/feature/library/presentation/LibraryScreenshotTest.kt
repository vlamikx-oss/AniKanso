// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The Library in every window of the form-factor matrix. */
class LibraryScreenshotTest : ScreenshotTest() {

    @Test
    fun guest() = captureFormFactors("LibraryScreen_Guest") { LibraryGuestPreview() }
}
