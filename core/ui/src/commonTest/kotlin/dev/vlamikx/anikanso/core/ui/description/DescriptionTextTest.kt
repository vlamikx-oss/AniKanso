// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.description

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DescriptionTextTest {

    private val opened = mutableListOf<String>()
    private var revealed by mutableStateOf(emptySet<Int>())

    @Test
    fun aTapOnTheChipShowsTheSpoiler() = runComposeUiTest {
        show(SPOILER_HTML)
        onNodeWithText("the clerk", substring = true).assertDoesNotExist()

        onNodeWithText("Spoiler").performClick()

        onNodeWithText("It was the clerk, says Mia.").assertIsDisplayed()
        onNodeWithText("Spoiler").assertDoesNotExist()
    }

    @Test
    fun aLinkGivesItsAddress() = runComposeUiTest {
        show(SPOILER_HTML)

        onNodeWithText("says Mia.", substring = true).performFirstLinkClick()

        assertEquals(listOf("https://example.com/mia"), opened)
    }

    @Test
    fun aLinkToAScreenOfTheAppOpensThere() = runComposeUiTest {
        val openedInApp = mutableListOf<String>()
        show(SPOILER_HTML, openInApp = openedInApp::add)

        onNodeWithText("says Mia.", substring = true).performFirstLinkClick()

        assertEquals(listOf("https://example.com/mia"), openedInApp)
        assertEquals(emptyList(), opened)
    }

    @Test
    fun theKeyboardRevealsASpoilerAndGoesOnFromThere() = runComposeUiTest {
        show(SPOILER_HTML)

        // The text comes first, for a selection by keyboard.
        press(Key.Tab)
        press(Key.Tab)
        press(Key.Enter)
        assertEquals(setOf(0), revealed)

        // The link is what comes after the spoiler.
        press(Key.Enter)
        assertEquals(listOf("https://example.com/mia"), opened)
        press(Key.Tab)
        onNodeWithText("After").assertIsFocused()
    }

    @Test
    fun longTextEndsAfterItsLines() = runComposeUiTest {
        var layout: TextLayoutResult? = null
        show("one<br>two<br>three", maxLines = 2) { layout = it }

        waitForIdle()

        assertTrue(checkNotNull(layout).hasVisualOverflow)
        assertEquals(2, layout.lineCount)
    }

    private fun ComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(
        html: String,
        maxLines: Int = Int.MAX_VALUE,
        openInApp: (String) -> Boolean = { false },
        onTextLayout: (TextLayoutResult) -> Unit = {},
    ) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            Column {
                CompositionLocalProvider(LocalInAppLinks provides openInApp) {
                    DescriptionText(
                        html = html,
                        revealedSpoilers = revealed,
                        onRevealSpoiler = { revealed += it },
                        onOpenLink = { opened += it },
                        maxLines = maxLines,
                        onTextLayout = onTextLayout,
                    )
                }
                Button(onClick = {}) { Text("After") }
            }
        }
    }
}

private const val SPOILER_HTML = "<p>It was <span class='markdown_spoiler'><span>the clerk</span></span>, says " +
    "<a href='https://example.com/mia'>Mia</a>.</p>"
