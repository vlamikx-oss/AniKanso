// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import kotlin.test.Test
import kotlin.test.assertEquals

/** App-wide shortcuts, as a keyboard user presses them. On the JVM these run with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class KeyboardShortcutsTest {

    @Test
    fun aShortcutWorksBeforeAnythingHasFocus() = runComposeUiTest {
        var refreshed = 0
        setContent {
            KeyboardShortcutRoot(mapOf(AppShortcuts.Refresh to { refreshed++ })) {
                Button(onClick = {}) { Text("Elsewhere") }
            }
        }

        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(1, refreshed)
    }

    @Test
    fun aShortcutStillWorksWhileTheContentHasFocus() = runComposeUiTest {
        var refreshed = 0
        var clicked = 0
        setContent {
            KeyboardShortcutRoot(mapOf(AppShortcuts.Refresh to { refreshed++ })) {
                Button(onClick = { clicked++ }) { Text("Elsewhere") }
            }
        }

        onRoot().performKeyInput { pressKey(Key.Tab) }
        onNodeWithText("Elsewhere").assertIsFocused()
        onRoot().performKeyInput {
            pressKey(Key.Enter)
            withKeyDown(Key.CtrlLeft) { pressKey(Key.R) }
        }

        assertEquals(1, clicked)
        assertEquals(1, refreshed)
    }

    @Test
    fun theWrongModifiersDoNothing() = runComposeUiTest {
        var refreshed = 0
        setContent {
            KeyboardShortcutRoot(mapOf(AppShortcuts.Refresh to { refreshed++ })) {}
        }

        onRoot().performKeyInput {
            pressKey(Key.R)
            withKeyDown(Key.CtrlLeft) { withKeyDown(Key.ShiftLeft) { pressKey(Key.R) } }
        }

        assertEquals(0, refreshed)
    }

    @Test
    fun holdingAShortcutDownRunsItOnce() = runComposeUiTest {
        var wentBack = 0
        setContent {
            KeyboardShortcutRoot(mapOf(AppShortcuts.Back to { wentBack++ })) {}
        }

        onRoot().performKeyInput {
            withKeyDown(Key.AltLeft) {
                keyDown(Key.DirectionLeft)
                // Long enough for the key to repeat: more presses arrive, and no release until the end.
                advanceEventTime(2_000)
                keyUp(Key.DirectionLeft)
            }
        }

        assertEquals(1, wentBack)
    }

    @Test
    fun aScreenShownInsideTheRootAddsItsOwnShortcut() = runComposeUiTest {
        var refreshed = 0
        setContent {
            KeyboardShortcutRoot(actions = emptyMap()) {
                KeyboardShortcutAction(AppShortcuts.Refresh) { refreshed++ }
            }
        }

        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(1, refreshed)
    }

    @Test
    fun theNewestScreenGetsTheShortcutAndTheOneBelowGetsItBackWhenItLeaves() = runComposeUiTest {
        val refreshed = mutableListOf<String>()
        var topShown by mutableStateOf(true)
        setContent {
            KeyboardShortcutRoot(actions = emptyMap()) {
                KeyboardShortcutAction(AppShortcuts.Refresh) { refreshed += "below" }
                if (topShown) KeyboardShortcutAction(AppShortcuts.Refresh) { refreshed += "top" }
            }
        }

        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }
        topShown = false
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(listOf("top", "below"), refreshed)
    }

    @Test
    fun aShortcutOfAScreenThatLeftDoesNothing() = runComposeUiTest {
        var refreshed = 0
        var shown by mutableStateOf(true)
        setContent {
            KeyboardShortcutRoot(actions = emptyMap()) {
                if (shown) KeyboardShortcutAction(AppShortcuts.Refresh) { refreshed++ }
            }
        }

        shown = false
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(0, refreshed)
    }

    @Test
    fun outsideTheRootTheStateRunsWhatAShortcutRunsAndHasNothingForAShortcutNoScreenAdded() = runComposeUiTest {
        val ran = mutableListOf<String>()
        var screenShown by mutableStateOf(true)
        val state = KeyboardShortcutState()
        setContent {
            KeyboardShortcutRoot(actions = mapOf(AppShortcuts.Refresh to { ran += "app" }), state = state) {
                if (screenShown) KeyboardShortcutAction(AppShortcuts.Back) { ran += "screen" }
            }
        }
        waitForIdle()

        state.actionFor(AppShortcuts.Back)?.invoke()
        state.actionFor(AppShortcuts.Refresh)?.invoke()
        screenShown = false
        waitForIdle()

        assertEquals(listOf("screen", "app"), ran)
        assertEquals(null, state.actionFor(AppShortcuts.Back))
    }

    @Test
    fun theArrowKeysMoveTheFocus() = runComposeUiTest {
        val clicked = mutableListOf<String>()
        setContent {
            KeyboardShortcutRoot(actions = emptyMap()) {
                Column {
                    listOf("First", "Second").forEach { label ->
                        Button(onClick = { clicked += label }) { Text(label) }
                    }
                }
            }
        }

        onRoot().performKeyInput {
            pressKey(Key.Tab)
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
            pressKey(Key.DirectionUp)
            pressKey(Key.Enter)
        }

        assertEquals(listOf("Second", "First"), clicked)
    }

    @Test
    fun everyShortcutHasALabel() = runComposeUiTest {
        val labels = mutableListOf<String>()
        setContent {
            AppShortcuts.ScreenShortcuts.keys.forEach { labels += shortcutLabel(it) }
            listOfNotNull(AppShortcuts.Settings, AppShortcuts.destination(0), AppShortcuts.destination(8)).forEach {
                labels += shortcutLabel(it)
            }
        }
        waitForIdle()

        assertEquals(listOf("Alt+←", "Ctrl+R", "Ctrl+F", "Ctrl+,", "Ctrl+1", "Ctrl+9"), labels)
    }

    @Test
    fun theDestinationShortcutsAreCtrlAndTheirPosition() {
        assertEquals(KeyboardShortcut(Key.One, ctrl = true), AppShortcuts.destination(0))
        assertEquals(KeyboardShortcut(Key.Nine, ctrl = true), AppShortcuts.destination(8))
        assertEquals(null, AppShortcuts.destination(9))
    }
}
