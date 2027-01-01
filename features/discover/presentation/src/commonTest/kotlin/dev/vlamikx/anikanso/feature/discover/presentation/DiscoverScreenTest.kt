// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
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

        assertEquals(DiscoverEvent.RowsOnScreen(setOf(LandingRow.TRENDING_ANIME)), events.last())
    }

    @Test
    fun theSwitchReportsTheTypeThatWasPicked() = runComposeUiTest {
        show(posters)

        onNodeWithText("Anime").assertIsSelected()
        onNodeWithText("Manga").assertIsNotSelected().performClick()

        assertEquals(DiscoverEvent.TypePicked(MediaType.MANGA), events.last())
    }

    /** The smoke test taps it by this tag. */
    @Test
    fun aPosterOpensItsTitle() = runComposeUiTest {
        show(RowContent.Loaded(persistentListOf(media(7)), TitleLanguage.ENGLISH))
        events.clear()

        onNodeWithTag("discover-chart-card").performClick()

        assertEquals(listOf<DiscoverEvent>(DiscoverEvent.MediaClicked(7)), events)
    }

    @Test
    fun theFieldAtTheTopOpensTheSearch() = runComposeUiTest {
        show(posters)

        onNodeWithTag("discover-open-search").assertTextEquals("Search anime, manga, characters, staff").performClick()

        assertEquals(DiscoverEvent.SearchClicked, events.last())
    }

    @Test
    fun theHeaderAndTheLastTileOpenTheWholeList() = seeAllOpensAllOf(LandingRow.TRENDING_ANIME)

    @Test
    fun soDoThoseOfASeason() = seeAllOpensAllOf(LandingRow.POPULAR_THIS_SEASON)

    private fun seeAllOpensAllOf(row: LandingRow) = runComposeUiTest {
        show(posters, row)
        waitForIdle()
        events.clear()

        onNodeWithText("See all").performClick()
        // The landing itself scrolls, and so does its one row, by 15 posters to the tile.
        onAllNodes(hasScrollToIndexAction())[1].performScrollToIndex(15)
        onAllNodesWithText("See all").onLast().performClick()

        assertEquals(List<DiscoverEvent>(2) { DiscoverEvent.SeeAllClicked(row) }, events)
    }

    /** AniList can give the same title twice, and a list that has it as the key of two items crashes. */
    @Test
    fun aRowMayHoldATitleTwice() = runComposeUiTest {
        show(RowContent.Loaded(persistentListOf(media(1), media(1)), TitleLanguage.ROMAJI))

        onAllNodesWithText("Title 1").assertCountEquals(2)
    }

    @Test
    fun theKeyboardAloneRetriesAndRefreshes() = runComposeUiTest {
        show(RowContent.Failed(LoadFailure.Offline))
        waitForIdle()
        events.clear()

        onRoot().performKeyInput {
            // Past the search, the switch and the header's "See all".
            repeat(TABS_TO_THE_ROW) { pressKey(Key.Tab) }
            pressKey(Key.Enter)
            withKeyDown(Key.CtrlLeft) { pressKey(Key.R) }
        }

        assertEquals(listOf(DiscoverEvent.Retry(LandingRow.TRENDING_ANIME), DiscoverEvent.Refresh), events)
    }

    @Test
    fun ctrlFOpensTheSearch() = runComposeUiTest {
        show(posters)
        waitForIdle()
        events.clear()

        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }

        assertEquals(listOf<DiscoverEvent>(DiscoverEvent.SearchClicked), events)
    }

    @Test
    fun theKeyboardAloneReachesThePostersOutsideTheWindow() = runComposeUiTest {
        show(posters)

        onRoot().performKeyInput {
            repeat(TABS_TO_THE_ROW) { pressKey(Key.Tab) }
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

    private fun ComposeUiTest.show(content: RowContent, row: LandingRow = LandingRow.TRENDING_ANIME) = setContent {
        InTheApp {
            DiscoverScreen(
                state = DiscoverState(row.type, persistentListOf(ShownRow(row, content))),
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

    private companion object {
        /** The search, the two halves of the switch, the header's button, and then the row's first item. */
        const val TABS_TO_THE_ROW = 5
    }
}
