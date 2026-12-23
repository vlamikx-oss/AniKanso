// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The login in every window of the form-factor matrix. The spinners stand still in inspection mode. */
class LoginScreenshotTest : ScreenshotTest() {

    @Test
    fun waiting() = captureFormFactors("LoginScreen_Waiting", inspectionMode = true) { LoginWaitingPreview() }

    @Test
    fun loggingIn() = captureFormFactors("LoginScreen_LoggingIn", inspectionMode = true) { LoginLoggingInPreview() }

    @Test
    fun cancelled() = captureFormFactors("LoginScreen_Cancelled") { LoginCancelledPreview() }

    @Test
    fun offline() = captureFormFactors("LoginScreen_Offline") { LoginOfflinePreview() }

    @Test
    fun notAnswering() = captureFormFactors("LoginScreen_NotAnswering") { LoginNotAnsweringPreview() }

    @Test
    fun failed() = captureFormFactors("LoginScreen_Failed") { LoginFailedPreview() }
}
