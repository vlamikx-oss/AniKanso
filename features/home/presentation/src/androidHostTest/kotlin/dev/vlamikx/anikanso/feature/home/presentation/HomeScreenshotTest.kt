// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** Home in every window of the form-factor matrix. */
class HomeScreenshotTest : ScreenshotTest() {

    @Test
    fun guest() = captureFormFactors("HomeScreen_Guest") { HomeGuestPreview() }

    @Test
    fun lapsed() = captureFormFactors("HomeScreen_Lapsed") { HomeLapsedPreview() }
}
