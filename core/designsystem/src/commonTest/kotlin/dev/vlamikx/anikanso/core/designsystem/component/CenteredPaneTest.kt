// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CenteredPaneTest {

    @Test
    fun aNarrowWindowGivesTheContentItsWholeWidth() = assertPane(windowWidth = 411.dp, paneWidth = 411.dp)

    @Test
    fun aWideWindowCentresTheContentAtItsWidest() = assertPane(windowWidth = 1000.dp, paneWidth = 840.dp)

    private fun assertPane(windowWidth: Dp, paneWidth: Dp) = runComposeUiTest {
        setContent {
            Box(Modifier.requiredWidth(windowWidth).testTag(WINDOW)) {
                CenteredPane { Box(Modifier.fillMaxWidth().height(10.dp).testTag(CONTENT)) }
            }
        }

        val window = onNodeWithTag(WINDOW).getUnclippedBoundsInRoot()
        val content = onNodeWithTag(CONTENT).getUnclippedBoundsInRoot()
        assertEquals(paneWidth, content.width)
        assertEquals(content.left - window.left, window.right - content.right)
    }
}

private const val WINDOW = "window"
private const val CONTENT = "content"
