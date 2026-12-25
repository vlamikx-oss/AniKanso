// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The snackbars about the Outbox, in every window of the form-factor matrix. */
class OutboxMessagesScreenshotTest : ScreenshotTest() {

    @Test
    fun conflicts() = captureFormFactors("OutboxMessages_Conflicts") { ConflictMessagesPreview() }

    @Test
    fun entries() = captureFormFactors("OutboxMessages_Entries") { EntryMessagesPreview() }
}
