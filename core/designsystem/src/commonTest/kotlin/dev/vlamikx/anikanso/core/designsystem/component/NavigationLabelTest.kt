// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.adaptive.NavigationLayout
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The labels of four destinations in the bar of a narrow phone. */
@OptIn(ExperimentalTestApi::class)
class NavigationLabelTest {

    @Test
    fun atTheLargestFontEveryLabelIsWholeOnOneLine() {
        labelsAt(fontScale = 2f).forEach { (label, layout) ->
            assertEquals(1, layout.lineCount, label)
            assertFalse(layout.hasVisualOverflow, "$label is cut off")
        }
    }

    @Test
    fun aLargeFontStillMakesTheLabelsLarger() {
        val normal = labelsAt(fontScale = 1f)
        val large = labelsAt(fontScale = 2f)

        Destinations.forEach { label ->
            assertTrue(large.getValue(label).size.height > normal.getValue(label).size.height, label)
        }
    }

    private fun labelsAt(fontScale: Float): Map<String, TextLayoutResult> {
        val layouts = mutableMapOf<String, TextLayoutResult>()
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                    AniKansoTheme(colorSource = ColorSource.Vermilion) {
                        AdaptiveNavigationScaffold(
                            navigationItems = {
                                Destinations.forEach { label ->
                                    item(false, onClick = {}, icon = {}, label = { NavigationLabel(label) })
                                }
                            },
                            modifier = Modifier.requiredWidth(360.dp),
                            layout = NavigationLayout.Bar,
                        ) {}
                    }
                }
            }
            Destinations.forEach { label ->
                val results = mutableListOf<TextLayoutResult>()
                val getLayout = onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
                    .config[SemanticsActions.GetTextLayoutResult].action
                assertEquals(true, getLayout?.invoke(results), "$label has no text layout")
                layouts[label] = results.single()
            }
        }
        return layouts
    }
}

private val Destinations = listOf("Home", "Library", "Discover", "Profile")
