// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** What stands in for content, and the login prompts, in every window of the form-factor matrix. */
class StateAndLoginScreenshotTest : ScreenshotTest() {

    @Test
    fun stateMessage() = captureFormFactors("StateMessage") { StateMessagePreview() }

    @Test
    fun statePage() = captureFormFactors("StatePage") { StatePagePreview() }

    @Test
    fun loadMoreFailure() = captureFormFactors("LoadMoreFailure") { LoadMoreFailurePreview() }

    @Test
    fun modalSheet() = captureFormFactors("ModalSheet") { ModalSheetPreview() }

    @Test
    fun placeholder() = captureFormFactors("Placeholder") { PlaceholderPreview() }

    @Test
    fun loginCard() = captureFormFactors("LoginCard") { LoginCardPreview() }

    @Test
    fun loginPage() = captureFormFactors("LoginPage") { LoginPagePreview() }

    @Test
    fun lapsedBanner() = captureFormFactors("LapsedBanner") { LapsedBannerPreview() }
}
