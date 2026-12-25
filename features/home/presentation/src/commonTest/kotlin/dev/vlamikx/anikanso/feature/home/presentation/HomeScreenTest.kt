// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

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

/** Home. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class HomeScreenTest {

    private val events = mutableListOf<HomeEvent>()

    /** The smoke test's flow, `.maestro/smoke.yaml`, waits for this tag, so it is spelled out here. */
    @Test
    fun theLoginCardHasTheTagTheSmokeTestWaitsFor() = runComposeUiTest {
        show(HomeState.Guest)

        onNodeWithTag("home-guest-card").assertIsDisplayed()
        onNodeWithText("Pick up where you left off").assertIsDisplayed()
    }

    @Test
    fun aGuestReachesTheLoginAndDiscoverWithTheKeyboard() = runComposeUiTest {
        show(HomeState.Guest)

        onRoot().performKeyInput {
            repeat(times = 2) {
                pressKey(Key.Tab)
                pressKey(Key.Enter)
            }
        }

        assertEquals(listOf(HomeEvent.LogInClicked, HomeEvent.BrowseDiscoverClicked), events)
    }

    @Test
    fun aViewerIsNotAskedToLogIn() = runComposeUiTest {
        show(HomeState.Viewer())

        onNodeWithTag("home-guest-card").assertDoesNotExist()
        onNodeWithText("Log in").assertDoesNotExist()
    }

    @Test
    fun aViewerWhoseSessionLapsedReachesTheLoginWithTheKeyboard() = runComposeUiTest {
        show(HomeState.Viewer(lapsed = true))
        onNodeWithText("AniList logged you out. Log in to sync your changes").assertIsDisplayed()

        onRoot().performKeyInput {
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }

        assertEquals(listOf<HomeEvent>(HomeEvent.LogInClicked), events)
    }

    private fun ComposeUiTest.show(state: HomeState) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap()) {
                HomeScreen(state = state, onEvent = { events += it })
            }
        }
    }
}
