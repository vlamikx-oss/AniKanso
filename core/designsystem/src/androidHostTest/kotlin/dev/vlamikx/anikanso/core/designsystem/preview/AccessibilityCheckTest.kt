// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalRoborazziApi::class)

package dev.vlamikx.anikanso.core.designsystem.preview

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.roborazziSystemPropertyTaskType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityViewCheckException
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertFailsWith

/**
 * The accessibility checks run on every capture. Without this test a setup that skips them, such as an old Android
 * version or Robolectric's legacy graphics, would pass every screen silently.
 */
class AccessibilityCheckTest : ScreenshotTest() {

    @Test
    fun anIconButtonWithoutALabelFailsTheCheck() {
        assumeTrue(
            "Roborazzi captures nothing, and so checks nothing, outside record and verify runs",
            roborazziSystemPropertyTaskType().isEnabled(),
        )
        assertFailsWith<AccessibilityViewCheckException> {
            captureFormFactors("UnlabeledIconButton", variants = PhoneOnly) {
                IconButtonFor(label = null)
            }
        }
    }
}

private val PhoneOnly = listOf(FormFactorVariant(FormFactor.Phone, dark = false))

@Composable
private fun IconButtonFor(label: String?) {
    AniKansoPreview {
        IconButton(onClick = {}) {
            Icon(ColorPainter(Color.Gray), contentDescription = label)
        }
    }
}
