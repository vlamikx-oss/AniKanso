// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The snackbars of a failed Sync and a failed refresh, in every window of the form-factor matrix. */
class FailureMessagesScreenshotTest : ScreenshotTest() {

    @Test
    fun failureMessages() = captureFormFactors("FailureMessages") { FailureMessagesPreview() }
}
