// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorMatrix
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The settings screen in every window of the form-factor matrix. */
class SettingsScreenshotTest : ScreenshotTest() {

    @Test
    fun settingsScreen() = captureFormFactors("SettingsScreen") { SettingsScreenPreview() }

    @Test
    fun loggedIn() = captureFormFactors("SettingsScreen_LoggedIn") { SettingsScreenLoggedInPreview() }

    @Test
    fun offline() = captureFormFactors("SettingsScreen_Offline") { SettingsScreenOfflinePreview() }

    @Test
    fun lapsed() = captureFormFactors("SettingsScreen_Lapsed") { SettingsScreenLapsedPreview() }

    @Test
    fun about() = captureFormFactors("AboutSection") { AboutSectionPreview() }

    /** Light ignores Pure black, so only the dark windows show it. */
    @Test
    fun pureBlack() = captureFormFactors("SettingsScreen_PureBlack", FormFactorMatrix.filter { it.dark }) {
        SettingsScreenPureBlackPreview()
    }
}
