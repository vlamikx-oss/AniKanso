// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The seasonal chart: both list layouts, its last format, a Season without anime, and the dialog that picks one. */
class SeasonalScreenshotTest : ScreenshotTest() {

    @Test
    fun standard() = capture("SeasonalScreen_Standard") { SeasonalStandardPreview() }

    @Test
    fun compact() = capture("SeasonalScreen_Compact") { SeasonalCompactPreview() }

    @Test
    fun oneFormat() = capture("SeasonalScreen_OneFormat") { SeasonalOneFormatPreview() }

    @Test
    fun empty() = capture("SeasonalScreen_Empty") { SeasonalEmptyPreview() }

    @Test
    fun oneFormatEmpty() = capture("SeasonalScreen_OneFormat_Empty") { SeasonalOneFormatEmptyPreview() }

    @Test
    fun seasonPicker() = capture("SeasonPicker") { SeasonPickerPreview() }

    private fun capture(name: String, preview: @Composable () -> Unit) =
        captureFormFactors(name, inspectionMode = true) { WithTestCover(preview) }
}
