// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import dev.vlamikx.anikanso.core.designsystem.theme.CoverThemePreview
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The components whose layout depends on the window, in every window of the form-factor matrix. */
class ComponentScreenshotTest : ScreenshotTest() {

    @Test
    fun adaptiveNavigationScaffold() = captureFormFactors("AdaptiveNavigationScaffold") {
        AdaptiveNavigationScaffoldPreview()
    }

    @Test
    fun wrappingRow() = captureFormFactors("WrappingRow") { WrappingRowPreview() }

    @Test
    fun centeredPane() = captureFormFactors("CenteredPane") { CenteredPanePreview() }

    @Test
    fun adaptiveGrid() = captureFormFactors("AdaptiveGrid") { AdaptiveGridPreview() }

    @Test
    fun coverTheme() = captureFormFactors("CoverTheme") { CoverThemePreview() }
}
