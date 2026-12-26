// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The poster of Discover's rows, in every window of the form-factor matrix. */
class MediaPosterScreenshotTest : ScreenshotTest() {

    @Test
    fun mediaPoster() = captureFormFactors("MediaPoster", inspectionMode = true) {
        WithTestCover { MediaPosterPreview() }
    }

    @Test
    fun mediaPosterLabel() = captureFormFactors("MediaPoster_Label", inspectionMode = true) {
        WithTestCover { MediaPosterLabelPreview() }
    }
}
