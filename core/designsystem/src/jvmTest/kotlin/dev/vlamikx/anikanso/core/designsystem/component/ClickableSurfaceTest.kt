// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class ClickableSurfaceTest {

    @Test
    fun theHighlightHasTheShapeAndTheContentIsNotCutOff() = runComposeUiTest {
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                Box(Modifier.background(Color.White).testTag(AREA)) {
                    ClickableSurface(onClick = {}, shape = CircleShape) {
                        Box(Modifier.size(100.dp)) {
                            Box(Modifier.align(Alignment.BottomEnd).size(10.dp).background(Color.Blue))
                        }
                    }
                }
            }
        }

        onNodeWithTag(AREA).performMouseInput { moveTo(center) }
        waitForIdle()

        val pixels = onNodeWithTag(AREA).captureToImage().toPixelMap()
        assertNotEquals(Color.White, pixels[pixels.width / 2, pixels.height / 2])
        assertEquals(Color.White, pixels[2, 2])
        assertEquals(Color.Blue, pixels[pixels.width - 2, pixels.height - 2])
    }
}

private const val AREA = "area"
