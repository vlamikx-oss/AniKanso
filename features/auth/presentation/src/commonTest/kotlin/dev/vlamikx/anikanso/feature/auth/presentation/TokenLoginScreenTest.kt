// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The desktop's login. */
@OptIn(ExperimentalTestApi::class)
class TokenLoginScreenTest {

    private val events = mutableListOf<String>()
    private var state by mutableStateOf(TokenLoginState())
    private val token = TextFieldState()

    @Test
    fun theKeyboardReachesEverythingInOrder() = runComposeUiTest {
        token.edit { append("a.b.c") }
        show()

        // Back, Open AniList, Copy link, the field, Show token, Log in.
        onRoot().performKeyInput {
            repeat(3) {
                pressKey(Key.Tab)
                pressKey(Key.Enter)
            }
            pressKey(Key.Tab)
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }
        onNodeWithContentDescription("Hide token").assertIsDisplayed()
        // The tooltip of the focused control is a root of its own.
        onAllNodes(isRoot()).onFirst().performKeyInput {
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }

        assertEquals(listOf("BackClicked", "OpenPageClicked", "CopyLinkClicked", "LogInClicked a.b.c"), events)
    }

    @Test
    fun enterInTheFieldLogsIn() = runComposeUiTest {
        token.edit { append("a.b.c") }
        show()

        onRoot().performKeyInput {
            repeat(4) { pressKey(Key.Tab) }
            pressKey(Key.Enter)
        }

        assertEquals(listOf("LogInClicked a.b.c"), events)
    }

    @Test
    fun thereIsNothingToLogInWithUntilATokenIsPasted() = runComposeUiTest {
        show()
        onNodeWithText("Log in").assertIsNotEnabled()

        onNode(hasSetTextAction()).performTextInput("a.b.c")

        onNodeWithText("Log in").assertIsEnabled()
        assertEquals(listOf("Edited"), events)
    }

    @Test
    fun theTokenIsMaskedUntilItIsShown() = runComposeUiTest {
        token.edit { append("a.b.c") }
        show()
        assertEquals("•••••", drawnToken())

        onNodeWithContentDescription("Show token").performClick()

        assertEquals("a.b.c", drawnToken())
    }

    @Test
    fun whileItLogsInTheButtonSaysSo() = runComposeUiTest {
        token.edit { append("a.b.c") }
        state = TokenLoginState(isLoggingIn = true)
        show()

        onNodeWithText("Logging in…").assertIsNotEnabled()
    }

    @Test
    fun eachProblemIsUnderTheField() = runComposeUiTest {
        token.edit { append("a.b.c") }
        show()
        val messages = mapOf(
            TokenLoginProblem.NotAToken to "That isn’t an AniList token",
            TokenLoginProblem.TokenRefused to "Couldn’t log in with this token. Get a new one",
            TokenLoginProblem.Offline to "You’re offline",
            TokenLoginProblem.NotAnswering to "AniList isn’t answering",
            TokenLoginProblem.KeyringLocked to "Your keyring is locked. Unlock it to log in",
            TokenLoginProblem.Other to "Couldn’t log in",
        )
        assertEquals(TokenLoginProblem.entries.toSet(), messages.keys)
        for ((problem, message) in messages) {
            state = TokenLoginState(problem = problem)

            // The field merges what stands under it into its own semantics.
            onNodeWithText(message, substring = true).assertIsDisplayed()
            onNodeWithText(if (problem == TokenLoginProblem.KeyringLocked) "Try again" else "Log in").assertIsEnabled()
        }
    }

    /** What the field draws. Its semantics have the token itself. */
    private fun ComposeUiTest.drawnToken(): String {
        val layouts = mutableListOf<TextLayoutResult>()
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            assertTrue(it(layouts))
        }
        return layouts.single().layoutInput.text.text
    }

    private fun ComposeUiTest.show() = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap()) {
                TokenLoginScreen(
                    state = state,
                    // An event with a token doesn't show it.
                    onEvent = { events += if (it is TokenLoginEvent.LogInClicked) "$it ${it.paste}" else "$it" },
                    token = token,
                )
            }
        }
    }
}
