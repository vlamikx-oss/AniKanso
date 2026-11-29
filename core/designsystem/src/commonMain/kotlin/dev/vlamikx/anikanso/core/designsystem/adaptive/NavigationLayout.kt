// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.adaptive

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

/** Where the app's top-level navigation goes. */
enum class NavigationLayout {
    /** A bar along the bottom, for a narrow window. */
    Bar,

    /** A rail along the start edge, for a window at least [MinRailWidth] wide. */
    Rail,
}

/**
 * The narrowest window that gets a rail: the lower bound of Material's medium width class, which an unfolded foldable,
 * a tablet and most desktop windows have.
 */
val MinRailWidth: Dp = WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND.dp

/** The [NavigationLayout] for a window [windowWidth] wide. */
fun navigationLayoutFor(windowWidth: Dp): NavigationLayout =
    if (windowWidth >= MinRailWidth) NavigationLayout.Rail else NavigationLayout.Bar

/**
 * The [NavigationLayout] for the current window, from its window size class. It changes as the window is resized,
 * folded or rotated.
 */
@Composable
fun currentNavigationLayout(): NavigationLayout =
    navigationLayoutFor(currentWindowAdaptiveInfoV2().windowSizeClass.minWidthDp.dp)
