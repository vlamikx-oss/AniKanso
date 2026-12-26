// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The licences list, and the text of a licence, in every window of the form-factor matrix. */
class LicencesScreenshotTest : ScreenshotTest() {

    @Test
    fun licencesScreen() = captureFormFactors("LicencesScreen") { LicencesScreenPreview() }

    @Test
    fun licenceText() = captureFormFactors("LicenceText") { LicenceTextPreview() }
}
