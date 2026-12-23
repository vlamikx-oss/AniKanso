// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import kotlin.test.Test
import kotlin.test.assertEquals

/** Library. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class LibraryScreenTest {

    private val events = mutableListOf<LibraryEvent>()

    @Test
    fun aGuestReachesTheLoginWithTheKeyboard() = runComposeUiTest {
        show(LibraryState.Guest)
        onNodeWithText("Your Library").assertIsDisplayed()

        onRoot().performKeyInput {
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }

        assertEquals(listOf<LibraryEvent>(LibraryEvent.LogInClicked), events)
    }

    @Test
    fun aViewerIsNotAskedToLogIn() = runComposeUiTest {
        show(LibraryState.Viewer)

        onNodeWithTag("library-screen").assertIsDisplayed()
        onNodeWithText("Your Library").assertDoesNotExist()
    }

    private fun ComposeUiTest.show(state: LibraryState) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap()) {
                LibraryScreen(state = state, onEvent = { events += it })
            }
        }
    }
}
