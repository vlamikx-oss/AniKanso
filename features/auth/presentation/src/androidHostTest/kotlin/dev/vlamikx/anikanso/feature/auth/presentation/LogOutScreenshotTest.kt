// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** What the logout's dialog has in it. The dialog itself is a window of its own, which no golden has. */
class LogOutScreenshotTest : ScreenshotTest() {

    @Test
    fun nothingToLose() = captureFormFactors("LogOutScreen") { LogOutPreview() }

    @Test
    fun othersPendingEdits() = captureFormFactors("LogOutScreen_PendingEdits") { LogOutPendingEditsPreview() }

    @Test
    fun sending() = captureFormFactors("LogOutScreen_Sending") { LogOutSendingPreview() }

    @Test
    fun offline() = captureFormFactors("LogOutScreen_Offline") { LogOutOfflinePreview() }

    @Test
    fun lapsed() = captureFormFactors("LogOutScreen_Lapsed") { LogOutLapsedPreview() }
}
