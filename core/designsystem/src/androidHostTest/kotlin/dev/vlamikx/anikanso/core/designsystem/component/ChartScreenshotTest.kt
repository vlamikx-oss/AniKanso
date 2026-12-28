// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The charts in light, dark, black and a cover's colours, in every window of the form-factor matrix. */
class ChartScreenshotTest : ScreenshotTest() {

    @Test
    fun verticalBars() = captureFormFactors("VerticalBars") { VerticalBarsPreview() }

    @Test
    fun verticalBarsPureBlack() = captureFormFactors("VerticalBars_PureBlack") { VerticalBarsPureBlackPreview() }

    @Test
    fun stackedBar() = captureFormFactors("StackedBar") { StackedBarPreview() }

    @Test
    fun stackedBarPureBlack() = captureFormFactors("StackedBar_PureBlack") { StackedBarPureBlackPreview() }

    @Test
    fun inCoverColors() = captureFormFactors("Charts_CoverColors") { ChartsInCoverColorsPreview() }
}
