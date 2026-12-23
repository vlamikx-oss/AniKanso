// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LoadFailure
import kotlin.test.Test
import kotlin.test.assertEquals

/** The login. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class LoginScreenTest {

    private val events = mutableListOf<LoginEvent>()

    @Test
    fun whileItWaitsTheKeyboardReachesBackAndAniListsPage() = runComposeUiTest {
        show(LoginState.Waiting)
        onNodeWithText("Waiting for AniList…").assertIsDisplayed()

        pressEachControl(count = 2)

        assertEquals(listOf(LoginEvent.BackClicked, LoginEvent.OpenAgainClicked), events)
    }

    @Test
    fun whileItLogsInOnlyBackIsLeft() = runComposeUiTest {
        show(LoginState.LoggingIn)
        onNodeWithText("Logging in…").assertIsDisplayed()

        pressEachControl(count = 2)

        assertEquals(setOf<LoginEvent>(LoginEvent.BackClicked), events.toSet())
    }

    @Test
    fun aCancelledLoginSaysWhyAndCanBeTriedAgain() =
        assertTryAgain(LoginState.Cancelled, "You didn’t log in", "AniList’s page closed before you approved AniKanso.")

    @Test
    fun offlineSaysSo() = assertTryAgain(LoginState.Failed(LoadFailure.Offline), "You’re offline")

    @Test
    fun aniListNotAnsweringSaysSo() =
        assertTryAgain(LoginState.Failed(LoadFailure.NotAnswering), "AniList isn’t answering")

    @Test
    fun anythingElseSaysItCouldNotLogIn() = assertTryAgain(LoginState.Failed(LoadFailure.Other), "Couldn’t log in")

    private fun assertTryAgain(state: LoginState, vararg words: String) = runComposeUiTest {
        show(state)
        words.forEach { onNodeWithText(it).assertIsDisplayed() }

        pressEachControl(count = 2)

        assertEquals(listOf(LoginEvent.BackClicked, LoginEvent.TryAgainClicked), events)
    }

    /** Moves to the next [count] controls one by one and presses each. */
    private fun ComposeUiTest.pressEachControl(count: Int) = onRoot().performKeyInput {
        repeat(count) {
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }
    }

    private fun ComposeUiTest.show(state: LoginState) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap()) {
                LoginScreen(state = state, onEvent = { events += it })
            }
        }
    }
}
