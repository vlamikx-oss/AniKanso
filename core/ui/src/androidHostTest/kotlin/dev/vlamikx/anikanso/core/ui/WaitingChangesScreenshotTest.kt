// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The changes that wait to sync, in every window of the form-factor matrix. */
class WaitingChangesScreenshotTest : ScreenshotTest() {

    @Test
    fun waitingChanges() = captureFormFactors("WaitingChanges") { WaitingChangesPreview() }
}
