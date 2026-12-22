// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Discover's landing. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class DiscoverScreenTest {

    private val events = mutableListOf<DiscoverEvent>()
    private val posters = RowContent.Loaded((1..15).map(::media).toImmutableList(), TitleLanguage.ROMAJI)

    /** The smoke test's flow, `.maestro/smoke.yaml`, waits for these tags, so they are spelled out here. */
    @Test
    fun theScreenAndItsPostersHaveTheTagsTheSmokeTestWaitsFor() = runComposeUiTest {
        show(posters)

        onNodeWithTag("discover-screen").assertIsDisplayed()
        onAllNodesWithTag("discover-chart-card").onFirst().assertIsDisplayed()
    }

    @Test
    fun theRowsOnScreenAreReported() = runComposeUiTest {
        show(RowContent.Loading)
        waitForIdle()

        assertEquals(DiscoverEvent.RowsOnScreen(setOf(Chart.TRENDING_ANIME)), events.last())
    }

    @Test
    fun theKeyboardAloneRetriesAndRefreshes() = runComposeUiTest {
        show(RowContent.Failed(LoadFailure.Offline))
        waitForIdle()
        events.clear()

        onRoot().performKeyInput {
            pressKey(Key.Tab)
            pressKey(Key.Enter)
            withKeyDown(Key.CtrlLeft) { pressKey(Key.R) }
        }

        assertEquals(listOf(DiscoverEvent.Retry(Chart.TRENDING_ANIME), DiscoverEvent.Refresh), events)
    }

    @Test
    fun theKeyboardAloneReachesThePostersOutsideTheWindow() = runComposeUiTest {
        show(posters)

        onRoot().performKeyInput {
            pressKey(Key.Tab)
            repeat(14) { pressKey(Key.DirectionRight) }
        }

        onNodeWithText("Title 15").assertIsFocused().assertIsDisplayed()
    }

    @Test
    fun pullingDownRefreshes() = runComposeUiTest {
        show(posters)

        onNodeWithTag("discover-screen").performTouchInput { swipeDown(startY = centerY) }
        waitForIdle()

        assertTrue(DiscoverEvent.Refresh in events)
    }

    private fun ComposeUiTest.show(trending: RowContent) = setContent {
        InTheApp {
            DiscoverScreen(
                state = DiscoverState(persistentListOf(ChartRow(Chart.TRENDING_ANIME, trending))),
                onEvent = { events += it },
            )
        }
    }

    /** The app's theme and its root, which runs the shortcuts and moves the focus with the arrow keys. */
    @Composable
    private fun InTheApp(content: @Composable () -> Unit) {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap()) { content() }
        }
    }
}
