// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.adaptive.navigationLayoutFor
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlin.test.Test
import kotlin.test.assertEquals

/** How many columns the standard grid has inside the app's navigation, by the window's width. */
@OptIn(ExperimentalTestApi::class)
class AdaptiveGridTest {

    @Test
    fun aPhoneHasOneColumn() = assertEquals(1, columnsIn(windowWidth = 411.dp))

    @Test
    fun aFoldableBesideTheRailHasOneColumn() = assertEquals(1, columnsIn(windowWidth = 673.dp))

    @Test
    fun aWindowOf840DpBesideTheRailHasTwoColumns() = assertEquals(2, columnsIn(windowWidth = 840.dp))

    private fun columnsIn(windowWidth: Dp): Int {
        var columns = 0
        runComposeUiTest {
            setContent {
                AniKansoTheme(colorSource = ColorSource.Vermilion) {
                    AdaptiveNavigationScaffold(
                        navigationItems = { item(selected = true, onClick = {}, icon = {}, label = { Text("Home") }) },
                        modifier = Modifier.requiredWidth(windowWidth),
                        layout = navigationLayoutFor(windowWidth),
                    ) {
                        AdaptiveGrid { items(4) { Text("Title", Modifier.fillMaxWidth().testTag(ITEM)) } }
                    }
                }
            }
            val items = onAllNodesWithTag(ITEM)
            val tops = List(items.fetchSemanticsNodes().size) { items[it].getUnclippedBoundsInRoot().top }
            columns = tops.count { it == tops.first() }
        }
        return columns
    }
}

private const val ITEM = "item"
