// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlin.test.Test

/** A [Tooltip] names an icon-only control for a mouse or keyboard user. */
@OptIn(ExperimentalTestApi::class)
class TooltipTest {

    @Test
    fun hoveringTheControlShowsItsTooltip() = runComposeUiTest {
        setContent { IconWithTooltip() }

        onNodeWithTag(CONTROL).performMouseInput { moveTo(center) }

        waitUntilExactlyOneExists(hasText("Back (Alt+←)"))
    }

    @Test
    fun focusingTheControlWithTheKeyboardShowsItsTooltip() = runComposeUiTest {
        setContent { IconWithTooltip() }

        onRoot().performKeyInput { pressKey(Key.Tab) }

        waitUntilExactlyOneExists(hasText("Back (Alt+←)"))
    }
}

private const val CONTROL = "control"

@Composable
private fun IconWithTooltip() {
    AniKansoTheme(colorSource = ColorSource.Vermilion) {
        Tooltip("Back (Alt+←)") {
            IconButton(onClick = {}, modifier = Modifier.testTag(CONTROL)) { Text("←") }
        }
    }
}
