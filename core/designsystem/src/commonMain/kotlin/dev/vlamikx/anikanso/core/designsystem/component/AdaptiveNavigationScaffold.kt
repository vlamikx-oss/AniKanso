// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScope
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.adaptive.NavigationLayout
import dev.vlamikx.anikanso.core.designsystem.adaptive.currentNavigationLayout
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews

/**
 * The app's top-level navigation around [content]: a bar along the bottom of a narrow window and a rail along the
 * start edge of a wide one ([NavigationLayout]). [navigationItems] adds one `item` per top-level destination, each with a
 * [NavigationLabel], which shows whether or not the destination is selected (ADR-0074).
 */
@Composable
fun AdaptiveNavigationScaffold(
    navigationItems: NavigationSuiteScope.() -> Unit,
    modifier: Modifier = Modifier,
    layout: NavigationLayout = currentNavigationLayout(),
    content: @Composable () -> Unit,
) {
    NavigationSuiteScaffold(
        navigationSuiteItems = navigationItems,
        modifier = modifier,
        layoutType = when (layout) {
            NavigationLayout.Bar -> NavigationSuiteType.NavigationBar
            NavigationLayout.Rail -> NavigationSuiteType.NavigationRail
        },
        content = content,
    )
}

/**
 * The label of a destination in [AdaptiveNavigationScaffold], always on one line. A word that is wider than its item,
 * as with a large font, shrinks until it fits, but never below its size at the default font scale.
 */
@Composable
fun NavigationLabel(text: String, modifier: Modifier = Modifier) {
    val largest = LocalTextStyle.current.fontSize
    val atDefaultScale = with(LocalDensity.current) { largest.value.dp.toSp() }
    val smallest = if (atDefaultScale < largest) atDefaultScale else largest
    Text(
        text = text,
        modifier = modifier,
        autoSize = TextAutoSize.StepBased(minFontSize = smallest, maxFontSize = largest),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
    )
}

@FormFactorPreviews
@Composable
internal fun AdaptiveNavigationScaffoldPreview() {
    AniKansoPreview {
        AdaptiveNavigationScaffold(
            navigationItems = {
                PreviewDestinations.forEachIndexed { index, label ->
                    item(
                        selected = index == 0,
                        onClick = {},
                        // The label under the icon names the destination, so the icon doesn't.
                        icon = {
                            Icon(ColorPainter(MaterialTheme.colorScheme.onSurfaceVariant), contentDescription = null)
                        },
                        label = { NavigationLabel(label) },
                    )
                }
            },
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(PreviewDestinations.first(), style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

private val PreviewDestinations = listOf("Home", "Library", "Discover", "Profile")
