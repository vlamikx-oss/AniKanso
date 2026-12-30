// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import dev.vlamikx.anikanso.core.designsystem.icon.AppIconsPreview
import dev.vlamikx.anikanso.core.designsystem.theme.BlockThemePreview
import dev.vlamikx.anikanso.core.designsystem.theme.CoverThemePreview
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The components in every window of the form-factor matrix. */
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
    fun onBanner() = captureFormFactors("OnBanner") { OnBannerPreview() }

    @Test
    fun blockTheme() = captureFormFactors("BlockTheme") { BlockThemePreview() }

    @Test
    fun coverTheme() = captureFormFactors("CoverTheme") { CoverThemePreview() }

    @Test
    fun appIcons() = captureFormFactors("AppIcons") { AppIconsPreview() }

    @Test
    fun hint() = captureFormFactors("Hint") { HintPreview() }

    @Test
    fun iconValue() = captureFormFactors("IconValue") { IconValuePreview() }

    @Test
    fun statTile() = captureFormFactors("StatTile") { StatTilePreview() }

    @Test
    fun expandButton() = captureFormFactors("ExpandButton") { ExpandButtonPreview() }

    @Test
    fun iconToggle() = captureFormFactors("IconToggle") { IconTogglePreview() }

    @Test
    fun pillToggle() = captureFormFactors("PillToggle") { PillTogglePreview() }

    @Test
    fun pictureViewer() = captureFormFactors("PictureViewer", inspectionMode = true) {
        WithTestCover { PictureViewerPreview() }
    }

    @Test
    fun reorderableAdaptiveGrid() = captureFormFactors("ReorderableAdaptiveGrid") { ReorderableAdaptiveGridPreview() }

    @Test
    fun reorderableTileLifted() = captureFormFactors("ReorderableTileLifted") { ReorderableTileLiftedPreview() }
}
