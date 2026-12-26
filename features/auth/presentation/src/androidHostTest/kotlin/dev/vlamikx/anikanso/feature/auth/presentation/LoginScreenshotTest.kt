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

    /** What the login's dialog has in it. The dialog itself is a window of its own, which no golden has. */
    @Test
    fun differentViewer() = captureFormFactors("LoginScreen_DifferentViewer") { DifferentViewerPreview() }

    @Test
    fun desktopSteps() = captureFormFactors("TokenLoginScreen_Steps") { TokenLoginPreview() }

    @Test
    fun desktopLoggingIn() = captureFormFactors("TokenLoginScreen_LoggingIn") { TokenLoginLoggingInPreview() }

    @Test
    fun desktopNotAToken() = captureFormFactors("TokenLoginScreen_NotAToken") { TokenLoginNotATokenPreview() }

    @Test
    fun desktopRefused() = captureFormFactors("TokenLoginScreen_Refused") { TokenLoginRefusedPreview() }

    @Test
    fun desktopOffline() = captureFormFactors("TokenLoginScreen_Offline") { TokenLoginOfflinePreview() }

    @Test
    fun desktopNotAnswering() = captureFormFactors("TokenLoginScreen_NotAnswering") { TokenLoginNotAnsweringPreview() }

    @Test
    fun desktopKeyringLocked() =
        captureFormFactors("TokenLoginScreen_KeyringLocked") { TokenLoginKeyringLockedPreview() }

    @Test
    fun desktopFailed() = captureFormFactors("TokenLoginScreen_Failed") { TokenLoginFailedPreview() }
}
