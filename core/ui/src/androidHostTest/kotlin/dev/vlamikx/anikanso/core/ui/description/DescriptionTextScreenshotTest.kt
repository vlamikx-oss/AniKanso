// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.description

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** A description with its spoiler hidden and shown, in every window of the form-factor matrix. */
class DescriptionTextScreenshotTest : ScreenshotTest() {

    @Test
    fun hiddenAndRevealed() = captureFormFactors("DescriptionText") { DescriptionTextPreview() }
}
