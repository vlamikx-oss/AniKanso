// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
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
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.library.domain.TabCount
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Library. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class LibraryScreenTest {

    private val events = mutableListOf<LibraryEvent>()

    private val planning = LibraryTab.Status(MediaListStatus.PLANNING)
    private val list = LibraryTab.CustomList("Rainy evenings")
    private val loaded = LibraryContent.Loaded(
        tabs = persistentListOf(
            TabCount(LibraryTab.Status(MediaListStatus.CURRENT), 15),
            TabCount(planning, 4),
            TabCount(list, 2),
        ),
        selected = LibraryTab.Status(MediaListStatus.CURRENT),
        items = (1..15).map(::item).toImmutableList(),
    )
    private val page = LibraryState.Viewer(now = TestStart, type = MediaType.ANIME, content = loaded)

    @Test
    fun aGuestReachesTheLoginWithTheKeyboard() = runComposeUiTest {
        show(LibraryState.Guest)
        onNodeWithText("Your Library").assertIsDisplayed()

        press(listOf(Key.Tab, Key.Enter))

        assertEquals(listOf<LibraryEvent>(LibraryEvent.LogInClicked), events)
    }

    @Test
    fun theKeyboardAloneReachesTheSwitchTheTabsAndTheRows() = runComposeUiTest {
        show(page)

        press(listOf(Key.Tab, Key.Tab, Key.Enter))
        // Past the search, the sort, the layout and the open tab.
        press(listOf(Key.Tab, Key.Tab, Key.Tab, Key.Tab, Key.Tab, Key.Enter))
        press(listOf(Key.Tab, Key.Enter))
        press(listOf(Key.Tab, Key.Enter))
        press(listOf(Key.Tab, Key.Enter))
        screenRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(
            listOf(
                LibraryEvent.TypePicked(MediaType.MANGA),
                LibraryEvent.TabPicked(planning),
                LibraryEvent.TabPicked(list),
                LibraryEvent.TitleClicked(mediaId = 1),
                LibraryEvent.PlusOneClicked(mediaId = 1),
                LibraryEvent.Refresh,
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
                val edit = LibraryEvent.EditClicked(mediaId = 1)
                onNodeWithText("Title 1").performTouchInput { longClick() }
                onNodeWithText("Edit entry").assertDoesNotExist()
                assertEquals(listOf<LibraryEvent>(edit), events)

                onNodeWithText("Title 1").performMouseInput { rightClick() }
                onNodeWithText("Edit entry").performClick()
                assertEquals(listOf<LibraryEvent>(edit, edit), events)
            }
        }
    }

    @Test
    fun theKeyboardAloneSortsAndSwitchesTheLayout() = runComposeUiTest {
        show(page.copy(sort = LibrarySort(LibrarySortKey.TITLE, reversed = true)))

        press(listOf(Key.Tab, Key.Tab, Key.Tab, Key.Tab, Key.Enter))
        onNode(hasText("Title") and hasText("Z–A")).assertIsSelected()
        onNodeWithText("Last updated").assertIsNotSelected()
        // The menu is a window of its own, which has the keyboard while it is open.
        press(List(3) { Key.DirectionDown } + Key.Enter, root = onAllNodes(isRoot()).onLast())
        onNodeWithText("Last updated").assertDoesNotExist()
        // The keyboard is still where it opened the menu.
        press(listOf(Key.Tab, Key.Enter))

        assertEquals(
            listOf(LibraryEvent.SortPicked(LibrarySortKey.SCORE), LibraryEvent.LayoutPicked(ListLayout.Compact)),
            events,
        )
    }

    @Test
    fun theActiveSortSaysItsDirection() {
        val directions = mapOf(
            LibrarySortKey.LAST_UPDATED to ("Newest first" to "Oldest first"),
            LibrarySortKey.TITLE to ("A–Z" to "Z–A"),
            LibrarySortKey.SCORE to ("Highest first" to "Lowest first"),
            LibrarySortKey.PROGRESS to ("Highest first" to "Lowest first"),
            LibrarySortKey.LAST_ADDED to ("Newest first" to "Oldest first"),
            LibrarySortKey.STARTED to ("Newest first" to "Oldest first"),
            LibrarySortKey.COMPLETED to ("Newest first" to "Oldest first"),
        )
        for ((key, words) in directions) {
            for ((reversed, word) in listOf(false to words.first, true to words.second)) {
                runComposeUiTest {
                    show(page.copy(sort = LibrarySort(key, reversed)))

                    onNodeWithContentDescription("Sort").performClick()

                    onNodeWithText(word).assertIsSelected()
                }
            }
        }
    }

    @Test
    fun anotherSortStartsAtItsTop() = runComposeUiTest {
        var state by mutableStateOf(page)
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) { LibraryScreen(state = state, onEvent = {}) }
        }
        onNode(hasScrollToIndexAction()).performScrollToIndex(14)
        onNodeWithText("Title 1").assertDoesNotExist()

        state = page.copy(
            sort = LibrarySort(LibrarySortKey.TITLE),
            content = loaded.copy(items = loaded.items.reversed().toImmutableList()),
        )

        onNodeWithText("Title 15", substring = true).assertIsDisplayed()
        onNodeWithText("Title 14", substring = true).assertIsDisplayed()
    }

    @Test
    fun theLayoutToggleNamesTheOtherLayout() = runComposeUiTest {
        show(page.copy(layout = ListLayout.Compact))

        onNodeWithContentDescription("Switch to Standard").performClick()

        assertEquals(listOf<LibraryEvent>(LibraryEvent.LayoutPicked(ListLayout.Standard)), events)
    }

    @Test
    fun theArrowKeysReachTheRowsOutsideTheWindow() = runComposeUiTest {
        show(page)

        // Past the two halves of the switch, the search, the sort, the layout and the three tabs.
        repeat(9) { press(listOf(Key.Tab)) }
        repeat(14) { press(listOf(Key.DirectionDown)) }

        onNodeWithText("Title 15", substring = true).assertIsFocused().assertIsDisplayed()
    }

    @Test
    fun plusOneIsOnTheRowsBeingWatchedAndEndsAtTheLastEpisode() = runComposeUiTest {
        val rows = listOf(
            item(1),
            item(2).copy(status = MediaListStatus.REPEATING, progress = 5),
            item(3).copy(progress = 12),
            item(4).copy(status = MediaListStatus.PAUSED, progress = 7),
        )
        show(page.copy(content = loaded.copy(items = rows.toImmutableList())))

        onNodeWithContentDescription("Watched episode 6").performClick()
        onNodeWithContentDescription("Watched episode 13").assertIsNotEnabled()
        onNodeWithContentDescription("Watched episode 8").assertDoesNotExist()

        assertEquals(listOf<LibraryEvent>(LibraryEvent.PlusOneClicked(mediaId = 2)), events)
    }

    @Test
    fun waitingChangesSyncNowOrLogIn() {
        for ((lapsed, button, event) in listOf(
            Triple(false, "Sync now", LibraryEvent.Refresh),
            Triple(true, "Log in", LibraryEvent.LogInClicked),
        )) {
            events.clear()
            runComposeUiTest {
                // An empty type, so that the only other "Log in" is the banner's.
                show(page.copy(lapsed = lapsed, waitingChanges = 2, content = LibraryContent.Empty))

                onNodeWithContentDescription("2 changes waiting to sync").performClick()
                onAllNodesWithText(button).onLast().performClick()

                assertEquals(listOf<LibraryEvent>(event), events)
            }
        }
    }

    @Test
    fun aTabSaysItsNameAndCount() = runComposeUiTest {
        show(page)

        onNodeWithContentDescription("Watching: 15").assertIsSelected()
        onNodeWithContentDescription("Planning: 4").assertIsNotSelected()
        onNodeWithContentDescription("Rainy evenings: 2").assertIsNotSelected()
    }

    @Test
    fun aMangaIsRead() = runComposeUiTest {
        show(page.copy(type = MediaType.MANGA))

        onNodeWithContentDescription("Reading: 15").assertIsSelected()
        onNodeWithText("Anime").assertIsNotSelected()
        onNodeWithText("Manga").assertIsSelected()
    }

    @Test
    fun aFailedFirstSyncIsRetriedWithTheKeyboard() = runComposeUiTest {
        show(page.copy(content = LibraryContent.Failed(canRetry = true)))
        onNodeWithText("Couldn’t load your Library").assertIsDisplayed()

        press(List(6) { Key.Tab } + Key.Enter)

        assertEquals(listOf<LibraryEvent>(LibraryEvent.Retry), events)
    }

    @Test
    fun anEmptyTypeSaysWhichAndLeadsToDiscover() = runComposeUiTest {
        show(page.copy(type = MediaType.MANGA, content = LibraryContent.Empty))
        onNodeWithText("No manga in your Library yet").assertIsDisplayed()

        press(List(6) { Key.Tab } + Key.Enter)

        assertEquals(listOf<LibraryEvent>(LibraryEvent.BrowseDiscoverClicked), events)
    }

    @Test
    fun aLapsedViewerLogsInFromTheBannerOverTheirRows() = runComposeUiTest {
        show(page.copy(lapsed = true))
        onNodeWithText("Title 1", substring = true).assertIsDisplayed()

        press(List(6) { Key.Tab } + Key.Enter)

        assertEquals(listOf<LibraryEvent>(LibraryEvent.LogInClicked), events)
    }

    @Test
    fun pullingDownRefreshesTheRowsAndTheMessages() {
        for (content in listOf(loaded, LibraryContent.Empty, LibraryContent.Failed(canRetry = true))) {
            events.clear()
            runComposeUiTest {
                show(page.copy(content = content))

                onNodeWithTag("library-screen").performTouchInput { swipeDown(startY = centerY) }
                waitForIdle()

                assertTrue(LibraryEvent.Refresh in events, "$content")
            }
        }
    }

    @Test
    fun anotherTabFadesInAtItsTop() = runComposeUiTest {
        var state by mutableStateOf(page)
        show { state }
        onNode(hasScrollToIndexAction()).performScrollToIndex(14)
        onNodeWithText("Title 1").assertDoesNotExist()

        mainClock.autoAdvance = false
        state = page.copy(
            content = loaded.copy(selected = planning, items = (1..15).map { item(it + 100) }.toImmutableList()),
        )
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        // Both, while one fades into the other.
        onNodeWithText("Title 15").assertExists()
        onNodeWithText("Title 101").assertExists()

        mainClock.autoAdvance = true
        onNodeWithText("Title 15").assertDoesNotExist()
        onNodeWithText("Title 101").assertIsDisplayed()
    }

    @Test
    fun theOtherLayoutStartsAtTheTitleThatWasFirstInTheWindow() = runComposeUiTest {
        var state by mutableStateOf(page.copy(content = loaded.copy(items = (1..60).map(::item).toImmutableList())))
        show { state }
        onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        onNodeWithText("Title 31").assertIsDisplayed()

        state = state.copy(layout = ListLayout.Compact)

        onNodeWithText("Title 31").assertIsDisplayed()
        onNodeWithText("Title 1").assertDoesNotExist()
    }

    @Test
    fun aRemovedTitleFadesOutAndTheListStaysWhereItWas() = runComposeUiTest {
        var state by mutableStateOf(page)
        show { state }

        mainClock.autoAdvance = false
        state = page.copy(content = loaded.copy(items = loaded.items.filter { it.media.id != 2 }.toImmutableList()))
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        onNodeWithText("Title 1").assertIsDisplayed()

        mainClock.autoAdvance = true
        onNodeWithText("Title 2").assertDoesNotExist()
        onNodeWithText("Title 1").assertIsDisplayed()
        onNodeWithText("Title 3").assertIsDisplayed()
    }

    private fun item(id: Int) = LibraryItem(
        media = libraryRow(id, MediaListStatus.CURRENT).media,
        status = MediaListStatus.CURRENT,
        progress = 3,
        scoreRaw = 0,
        scoreFormat = ScoreFormat.POINT_10,
        titleLanguage = null,
    )

    private fun ComposeUiTest.press(keys: List<Key>, root: SemanticsNodeInteraction? = null) {
        for (key in keys) {
            // The tooltip of a focused tab is a root of its own, after the screen's.
            (root ?: screenRoot()).performKeyInput { pressKey(key) }
            waitForIdle()
        }
    }

    private fun ComposeUiTest.screenRoot() = onAllNodes(isRoot()).onFirst()

    private fun ComposeUiTest.show(state: LibraryState) = show { state }

    private fun ComposeUiTest.show(state: () -> LibraryState) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap()) {
                LibraryScreen(state = state(), onEvent = { events += it })
            }
        }
    }
}

/** Enough for an animation to have begun, and too few for it to end. */
private const val FEW_FRAMES = 3
