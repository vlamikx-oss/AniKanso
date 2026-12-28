// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.home.domain.HomeSection
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Home. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class HomeScreenTest {

    private val events = mutableListOf<HomeEvent>()
    private val ticks = mutableListOf<HapticFeedbackType>()

    private val loaded = watching((1..9).map(::item))
    private val page = HomeState.Viewer(now = TestStart, content = loaded)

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

        press(listOf(Key.Tab, Key.Enter, Key.Tab, Key.Enter))

        assertEquals(listOf(HomeEvent.LogInClicked, HomeEvent.BrowseDiscoverClicked), events)
    }

    @Test
    fun aViewerIsNotAskedToLogIn() = runComposeUiTest {
        show(page)

        onNodeWithTag("home-guest-card").assertDoesNotExist()
        onNodeWithText("Log in").assertDoesNotExist()
    }

    @Test
    fun theKeyboardAloneOpensLogsEditsAndRefreshes() = runComposeUiTest {
        show(page)
        onNodeWithText("Continue watching").assertIsDisplayed()

        press(listOf(Key.Tab, Key.Enter, Key.Tab, Key.Enter, Key.Tab, Key.Menu))
        // The menu is a window of its own, which has the keyboard while it is open.
        onAllNodes(isRoot()).onLast().performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }
        waitForIdle()
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(
            listOf(
                HomeEvent.TitleClicked(mediaId = 1),
                HomeEvent.PlusOneClicked(mediaId = 1),
                HomeEvent.EditClicked(mediaId = 2),
                HomeEvent.Refresh,
            ),
            events,
        )
    }

    @Test
    fun aLongPressOrTheMenuOfARowOpensItsEntry() {
        for (layout in ListLayout.entries) {
            events.clear()
            runComposeUiTest {
                show(page.copy(layout = layout))
                val edit = HomeEvent.EditClicked(mediaId = 1)
                onNodeWithText("Title 1").performTouchInput { longClick() }
                onNodeWithText("Edit entry").assertDoesNotExist()
                assertEquals(listOf<HomeEvent>(edit), events)

                onNodeWithText("Title 1").performMouseInput { rightClick() }
                onNodeWithText("Edit entry").performClick()
                assertEquals(listOf<HomeEvent>(edit, edit), events)
            }
        }
    }

    @Test
    fun plusOneTicksAndEndsAtTheLastEpisode() = runComposeUiTest {
        val manga = item(2).let { it.copy(progress = 34, media = it.media.copy(type = MediaType.MANGA)) }
        val rows = listOf(
            item(1).copy(progress = 7),
            manga,
            item(3).copy(progress = 12),
            item(4).copy(status = MediaListStatus.COMPLETED, progress = 11, showStatus = true),
        )
        show(page.copy(content = watching(rows), unfolded = persistentSetOf(HomeSection.ContinueWatching)))

        onNodeWithContentDescription("Read chapter 35").assertIsEnabled()
        onNodeWithContentDescription("Watched episode 13").assertIsNotEnabled()
        onNodeWithContentDescription("Watched episode 12").assertDoesNotExist()
        onNodeWithContentDescription("Caught up").assertIsDisplayed()
        onNodeWithContentDescription("Completed").assertIsDisplayed()
        assertEquals(emptyList(), ticks)
        onNodeWithContentDescription("Watched episode 8").performClick()

        assertEquals(listOf<HomeEvent>(HomeEvent.PlusOneClicked(mediaId = 1)), events)
        assertEquals(listOf(HapticFeedbackType.ContextClick), ticks)
    }

    @Test
    fun waitingChangesSyncNowOrLogIn() {
        for ((lapsed, button, event) in listOf(
            Triple(false, "Sync now", HomeEvent.Refresh),
            Triple(true, "Log in", HomeEvent.LogInClicked),
        )) {
            events.clear()
            runComposeUiTest {
                show(page.copy(lapsed = lapsed, waitingChanges = 2))

                onNodeWithContentDescription("2 changes waiting to sync").performClick()
                // The banner has a "Log in" too.
                onAllNodesWithText(button).onLast().performClick()

                assertEquals(listOf<HomeEvent>(event), events)
            }
        }
    }

    @Test
    fun aLapsedViewerLogsInFromTheBannerOverTheirRows() = runComposeUiTest {
        show(page.copy(lapsed = true))
        onNodeWithText("Title 1").assertIsDisplayed()

        press(listOf(Key.Tab, Key.Enter))

        assertEquals(listOf<HomeEvent>(HomeEvent.LogInClicked), events)
    }

    @Test
    fun aFailedFirstSyncIsRetriedUnlessTheSessionLapsed() {
        runComposeUiTest {
            show(page.copy(content = HomeContent.Failed(canRetry = true)))
            onNodeWithText("Couldn’t load your Library").assertIsDisplayed()

            press(listOf(Key.Tab, Key.Enter))

            assertEquals(listOf<HomeEvent>(HomeEvent.Retry), events)
        }
        runComposeUiTest {
            show(page.copy(lapsed = true, content = HomeContent.Failed(canRetry = false)))

            onNodeWithText("Couldn’t load your Library").assertIsDisplayed()
            onNodeWithText("Retry").assertDoesNotExist()
        }
    }

    @Test
    fun anEmptyLibraryLeadsToDiscover() = runComposeUiTest {
        show(page.copy(content = HomeContent.Empty))
        onNodeWithText("Your Library is empty").assertIsDisplayed()

        press(listOf(Key.Tab, Key.Enter))

        assertEquals(listOf<HomeEvent>(HomeEvent.BrowseDiscoverClicked), events)
    }

    @Test
    fun animeAndMangaHaveHeadingsOfTheirOwnInWords() = runComposeUiTest {
        show(
            page.copy(
                content = HomeContent.Loaded(
                    persistentListOf(
                        ShownSection(HomeSection.Airing, persistentListOf(item(1))),
                        ShownSection(HomeSection.ContinueReading, persistentListOf(item(2), item(3))),
                    ),
                ),
            ),
        )

        for (heading in listOf("Anime", "Airing", "Manga", "Continue reading")) {
            onNode(hasText(heading) and isHeading()).assertIsDisplayed()
        }
        onNodeWithText("Continue watching").assertDoesNotExist()
        onNodeWithText("New episodes").assertDoesNotExist()
    }

    @Test
    fun aLongSectionUnfoldsWithTheKeyboardAndFoldsAgain() = runComposeUiTest {
        var state by mutableStateOf(page)
        showState { state }
        onNodeWithText("Title 3").assertIsDisplayed()
        onNodeWithText("Title 4").assertDoesNotExist()

        // Two stops for each of the three rows, and then the button.
        press(List(7) { Key.Tab } + Key.Enter)
        assertEquals(listOf<HomeEvent>(HomeEvent.SectionToggled(HomeSection.ContinueWatching)), events)

        state = page.copy(unfolded = persistentSetOf(HomeSection.ContinueWatching))
        waitForIdle()
        onNodeWithText("Title 4").assertExists()
        onNodeWithTag("home-screen").performTouchInput { swipeUp() }
        waitForIdle()
        onNodeWithText("Show fewer").performClick()
        assertEquals(2, events.count { it == HomeEvent.SectionToggled(HomeSection.ContinueWatching) })
        state = page
        waitForIdle()
        // Back where the section starts, with its first row at the top.
        onNodeWithText("Continue watching").assertIsDisplayed()
        onNodeWithText("Title 1").assertIsDisplayed()
    }

    @Test
    fun unfoldingAtTheTopEdgeShowsTheNewRows() = runComposeUiTest {
        val both = HomeContent.Loaded(
            persistentListOf(
                ShownSection(HomeSection.ContinueWatching, (1..9).map(::item).toImmutableList()),
                ShownSection(HomeSection.ContinueReading, (11..40).map(::item).toImmutableList()),
            ),
        )
        var state by mutableStateOf(page.copy(content = both, unfolded = persistentSetOf(HomeSection.ContinueReading)))
        showState({ Modifier.requiredWidth(400.dp) }) { state }
        // A heading, a title and three rows come before the button.
        onNode(hasScrollToIndexAction()).performScrollToIndex(5)
        onNodeWithText("Title 2").assertDoesNotExist()

        onNodeWithText("Show all 9").performClick()
        state = state.copy(unfolded = persistentSetOf(HomeSection.ContinueWatching, HomeSection.ContinueReading))
        waitForIdle()

        onNodeWithText("Title 4").assertIsDisplayed()
    }

    @Test
    fun aResizedWindowStaysWhereItWas() = runComposeUiTest {
        val both = HomeContent.Loaded(
            persistentListOf(
                ShownSection(HomeSection.ContinueWatching, (1..30).map(::item).toImmutableList()),
                ShownSection(HomeSection.ContinueReading, (31..33).map(::item).toImmutableList()),
            ),
        )
        var width by mutableStateOf(400.dp)
        val shown = page.copy(content = both, unfolded = persistentSetOf(HomeSection.ContinueWatching))
        showState({ Modifier.requiredWidth(width) }) { shown }
        onNode(hasScrollToIndexAction()).performScrollToIndex(20)
        onNodeWithText("Title 31").assertDoesNotExist()

        width = 900.dp
        waitForIdle()

        onNodeWithText("Title 31").assertExists()
        onNodeWithText("Title 1").assertDoesNotExist()
        onNodeWithText("Title 19").assertExists()
    }

    @Test
    fun aShortSectionHasNothingToUnfold() = runComposeUiTest {
        show(page.copy(content = watching((1..3).map(::item))))

        onNodeWithText("Title 3").assertIsDisplayed()
        onNodeWithText("Show all", substring = true).assertDoesNotExist()
    }

    @Test
    fun caughtUpSaysSo() = runComposeUiTest {
        show(page.copy(content = HomeContent.CaughtUp))

        onNodeWithText("You’re all caught up").assertIsDisplayed()
    }

    @Test
    fun pullingDownRefreshesTheRowsAndTheMessages() {
        for (content in listOf(loaded, HomeContent.Empty, HomeContent.CaughtUp)) {
            events.clear()
            runComposeUiTest {
                show(page.copy(content = content))

                onNodeWithTag("home-screen").performTouchInput { swipeDown(startY = centerY) }
                waitForIdle()

                assertTrue(HomeEvent.Refresh in events, "$content")
            }
        }
    }

    @Test
    fun theFirstRowsAreSimplyThereAndLaterOnesFadeIn() = runComposeUiTest {
        var state by mutableStateOf(page.copy(read = false, content = HomeContent.Loading))
        showState { state }

        mainClock.autoAdvance = false
        state = page.copy(read = true, content = HomeContent.CaughtUp)
        repeat(2) { mainClock.advanceTimeByFrame() }
        onNodeWithText("You’re all caught up").assertIsDisplayed()

        state = page.copy(read = true)
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        // Both, while one fades into the other.
        onNodeWithText("You’re all caught up").assertExists()
        onNodeWithText("Title 1").assertExists()

        mainClock.autoAdvance = true
        onNodeWithText("You’re all caught up").assertDoesNotExist()
    }

    @Test
    fun plusOneKeepsTheKeyboardOnItsButton() = runComposeUiTest {
        var state by mutableStateOf(page)
        showState { state }
        press(listOf(Key.Tab, Key.Tab, Key.Enter))

        state = page.copy(content = watching(listOf(item(1).copy(progress = 4)) + (2..9).map(::item)))
        waitForIdle()
        onNodeWithContentDescription("Episode 4 of 12").assertExists()
        press(listOf(Key.Enter))

        assertEquals(List(2) { HomeEvent.PlusOneClicked(mediaId = 1) }, events.toList())
    }

    private fun watching(items: List<LibraryItem>) =
        HomeContent.Loaded(persistentListOf(ShownSection(HomeSection.ContinueWatching, items.toImmutableList())))

    private fun item(id: Int) = LibraryItem(
        media = homeEntry(id).media,
        status = MediaListStatus.CURRENT,
        progress = 3,
        scoreRaw = 0,
        scoreFormat = ScoreFormat.POINT_10,
        titleLanguage = null,
    )

    private fun ComposeUiTest.press(keys: List<Key>) {
        for (key in keys) {
            // The tooltip of a focused button is a root of its own, after the screen's.
            onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
            waitForIdle()
        }
    }

    private fun ComposeUiTest.show(state: HomeState) = showState { state }

    private fun ComposeUiTest.showState(modifier: () -> Modifier = { Modifier }, state: () -> HomeState) = setContent {
        val haptics = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                ticks += hapticFeedbackType
            }
        }
        CompositionLocalProvider(LocalHapticFeedback provides haptics) {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                KeyboardShortcutRoot(actions = emptyMap()) {
                    HomeScreen(state = state(), onEvent = { events += it }, modifier = modifier())
                }
            }
        }
    }
}

/** Enough for an animation to have begun, and too few for it to end. */
private const val FEW_FRAMES = 3
