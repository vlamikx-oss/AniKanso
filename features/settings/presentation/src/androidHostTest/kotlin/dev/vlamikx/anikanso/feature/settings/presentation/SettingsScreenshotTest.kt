// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The settings screen in every window of the form-factor matrix. */
class SettingsScreenshotTest : ScreenshotTest() {

    @Test
    fun settingsScreen() = captureFormFactors("SettingsScreen") { SettingsScreenPreview() }
}
