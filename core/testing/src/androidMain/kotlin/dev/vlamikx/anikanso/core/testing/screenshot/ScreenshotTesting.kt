// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalRoborazziApi::class)

package dev.vlamikx.anikanso.core.testing.screenshot

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalCursorBlinkEnabled
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityCheckOptions
import com.github.takahirom.roborazzi.RoborazziComposeCaptureOption
import com.github.takahirom.roborazzi.RoborazziComposeOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.checkRoboAccessibility
import com.github.takahirom.roborazzi.fontScale
import com.github.takahirom.roborazzi.inspectionMode
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory
import com.github.takahirom.roborazzi.size
import com.github.takahirom.roborazzi.uiMode
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorMatrix
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorVariant
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The base of a screenshot test on the Android host. It runs on Robolectric with real graphics, which the
 * accessibility checks need to see colours and text (ADR-0016).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("AbstractClassCanBeInterface") // JUnit and Robolectric read these annotations from superclasses only.
abstract class ScreenshotTest

/**
 * Captures [content] in every window of [variants], one image each, named `<name>_<variant>.png`. Pass a screen's
 * `@FormFactorPreviews` function as [content], so the previews and the goldens show the same thing.
 * [inspectionMode] draws it as Android Studio's preview does, where a test gives the pictures to Coil's preview handler
 * instead of loading them. A text cursor doesn't blink, or whether an image has it would depend on its timing.
 *
 * Roborazzi captures nothing in a plain test run: `recordRoborazziAndroidHostTest` records the goldens, and
 * `verifyRoborazziAndroidHostTest`, which `ciCheck` runs, compares with them.
 */
fun captureFormFactors(
    name: String,
    variants: List<FormFactorVariant> = FormFactorMatrix,
    inspectionMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    variants.forEach { variant ->
        captureRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "${name}_${variant.name}.png"),
            roborazziComposeOptions = variant.toComposeOptions(inspectionMode),
            content = { CompositionLocalProvider(LocalCursorBlinkEnabled provides false, content = content) },
        )
    }
}

private fun FormFactorVariant.toComposeOptions(inspectionMode: Boolean) = RoborazziComposeOptions {
    size(widthDp = formFactor.widthDp, heightDp = formFactor.heightDp)
    uiMode(if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
    fontScale(fontScale)
    inspectionMode(inspectionMode)
    addOption(AccessibilityCheck)
}

/**
 * Runs ATF's latest checks on the whole window just before it's captured, so a window that fails them leaves no image
 * behind. An error fails the test; a warning is only logged.
 */
private object AccessibilityCheck : RoborazziComposeCaptureOption {
    override fun beforeCapture() {
        onView(isRoot()).checkRoboAccessibility(RoborazziATFAccessibilityCheckOptions())
    }

    override fun afterCapture() = Unit
}
