// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** What a screen with nothing to show says, in every window of the form-factor matrix. */
class LoadMessagesScreenshotTest : ScreenshotTest() {

    @Test
    fun loading() = captureFormFactors("LoadingMessage", inspectionMode = true) { LoadingMessagePreview() }

    @Test
    fun offline() = captureFormFactors("LoadFailureMessage_Offline") { OfflineMessagePreview() }

    @Test
    fun notAnswering() = captureFormFactors("LoadFailureMessage_NotAnswering") { NotAnsweringMessagePreview() }

    @Test
    fun otherFailure() = captureFormFactors("LoadFailureMessage_Other") { OtherFailureMessagePreview() }
}
