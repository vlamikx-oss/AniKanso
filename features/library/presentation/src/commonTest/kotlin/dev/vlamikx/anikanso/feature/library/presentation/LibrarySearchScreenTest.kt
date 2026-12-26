// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.library.domain.LibraryFilters
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.library.domain.TabCount
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

/** The Library's search. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class LibrarySearchScreenTest {

    private val events = mutableListOf<LibraryEvent>()

    /** The window's Escape key, which the desktop turns into back. */
    private val escape = DirectNavigationEventInput()

    private val page = LibraryState.Viewer(
        now = TestStart,
        type = MediaType.ANIME,
        content = LibraryContent.Loaded(
            tabs = persistentListOf(TabCount(LibraryTab.Status(MediaListStatus.CURRENT), 1)),
            selected = LibraryTab.Status(MediaListStatus.CURRENT),
            items = persistentListOf(item(1, MediaListStatus.CURRENT)),
        ),
    )

    /** Ctrl+F, type, walk to what was found and open it, back to the field, and Escape. */
    @Test
    fun theKeyboardAloneSearchesAndLeaves() = runComposeUiTest {
        var state by mutableStateOf(page)
        show { state }

        press { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }
        assertEquals(listOf<LibraryEvent>(LibrarySearchEvent.Opened), events)
        state = page.copy(search = open())
        onNodeWithTag(FIELD).assertIsFocused()
        onNodeWithTag(FIELD).performTextInput("title 2")
        waitForIdle()
        assertEquals(LibrarySearchEvent.TextChanged("title 2"), events.last())
        state = state.copy(content = found(LibrarySearch("title 2"), item(2, MediaListStatus.PAUSED)))
        waitForIdle()
        events.clear()

        // Past the button that empties the field and the five filters.
        press { repeat(7) { pressKey(Key.Tab) } }
        press { pressKey(Key.Enter) }
        press { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }
        onNodeWithTag(FIELD).assertIsFocused()
        runOnIdle { escape.backCompleted() }

        assertEquals(listOf(LibraryEvent.TitleClicked(mediaId = 2), LibrarySearchEvent.Closed), events)
    }

    @Test
    fun theArrowAndItsShortcutCloseIt() = runComposeUiTest {
        show { page.copy(search = open()) }
        events.clear()

        onNodeWithContentDescription("Back").performClick()
        press { withKeyDown(Key.AltLeft) { pressKey(Key.DirectionLeft) } }

        assertEquals(listOf<LibraryEvent>(LibrarySearchEvent.Closed, LibrarySearchEvent.Closed), events)
    }

    @Test
    fun theTabsStayUntilSomethingIsSearchedFor() = runComposeUiTest {
        var state by mutableStateOf(page.copy(search = open()))
        show { state }
        onNodeWithContentDescription("Watching: 1").assertIsDisplayed()
        onNodeWithText("Search your anime").assertIsDisplayed()

        state = state.copy(content = found(LibrarySearch("title"), item(2, MediaListStatus.PAUSED)))

        onNodeWithContentDescription("Watching: 1").assertDoesNotExist()
        onNodeWithText("1 in every status").assertIsDisplayed()
        onNodeWithText("Title 2", substring = true).assertIsDisplayed()
    }

    @Test
    fun theFieldStartsEmptyEachTime() = runComposeUiTest {
        var state by mutableStateOf(page.copy(search = open()))
        show { state }
        onNodeWithTag(FIELD).performTextInput("title")

        state = page
        waitForIdle()
        state = page.copy(search = open())
        waitForIdle()

        onNodeWithText("Search your anime").assertIsDisplayed()
        assertEquals(LibrarySearchEvent.TextChanged(""), events.last())
    }

    /** Android keeps what was typed when it ends the app, and the search of the new ViewModel is another one. */
    @Test
    fun theFieldStartsEmptyAfterAndroidHasRestoredTheApp() = runComposeUiTest {
        var state by mutableStateOf(page.copy(search = open()))
        var registry by mutableStateOf(SaveableStateRegistry(restoredValues = null) { true })
        var isRunning by mutableStateOf(true)
        setContent {
            if (isRunning) {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { Library { state } }
            }
        }
        onNodeWithTag(FIELD).performTextInput("title")
        waitForIdle()
        val saved = runOnIdle { registry.performSave() }
        isRunning = false
        waitForIdle()
        registry = SaveableStateRegistry(saved) { true }
        state = page
        isRunning = true
        waitForIdle()

        state = page.copy(search = open().copy(openedAt = TestStart + 1.minutes))
        waitForIdle()

        onNodeWithText("Search your anime").assertIsDisplayed()
        onNodeWithTag(FIELD).assertIsFocused()
    }

    @Test
    fun statusesApplyTogetherWhenTheMenuCloses() = runComposeUiTest {
        show { page.copy(search = open(LibraryFilters(fromYear = 2020))) }
        events.clear()

        onNodeWithContentDescription("Status").performClick()
        onNodeWithText("Paused").performClick()
        onNodeWithText("Rewatching").performClick()
        assertEquals(emptyList<LibraryEvent>(), events)
        closeMenu()

        val statuses = setOf(MediaListStatus.PAUSED, MediaListStatus.REPEATING)
        val filters = LibraryFilters(statuses = statuses, fromYear = 2020)
        assertEquals(listOf<LibraryEvent>(LibrarySearchEvent.FiltersPicked(filters)), events)
    }

    @Test
    fun aMangaHasItsOwnWordsAndFormats() = runComposeUiTest {
        val statuses = setOf(MediaListStatus.CURRENT)
        show { page.copy(type = MediaType.MANGA, search = open(LibraryFilters(statuses = statuses))) }
        events.clear()
        onNodeWithText("Search your manga").assertIsDisplayed()
        onNodeWithContentDescription("Status: Reading").assertExists()
        onNodeWithContentDescription("Airing status").assertExists()

        onNodeWithContentDescription("Format").performClick()
        onNodeWithText("TV Short").assertDoesNotExist()
        onNodeWithText("Novel").performClick()
        closeMenu()

        val filters = LibraryFilters(statuses = statuses, formats = setOf(MediaFormat.NOVEL))
        assertEquals(listOf<LibraryEvent>(LibrarySearchEvent.FiltersPicked(filters)), events)
    }

    @Test
    fun setChipsSayTheirValuesAndClearForgetsThem() = runComposeUiTest {
        val filters = LibraryFilters(
            statuses = setOf(MediaListStatus.PAUSED, MediaListStatus.CURRENT),
            formats = setOf(MediaFormat.MOVIE, MediaFormat.TV),
            airing = setOf(MediaStatus.CANCELLED, MediaStatus.RELEASING),
            genres = setOf("Drama"),
            excludedGenres = setOf("Horror"),
            fromYear = 2010,
            toYear = 2019,
        )
        show { page.copy(search = open(filters)) }
        events.clear()

        onNodeWithContentDescription("Status: Watching, Paused").assertExists()
        onNodeWithContentDescription("Format: TV, Movie").assertExists()
        onNodeWithContentDescription("Airing status: Releasing, Cancelled").assertExists()
        onNodeWithContentDescription("Genres: Drama, −Horror").assertExists()
        onNodeWithContentDescription("Year: 2010–2019").assertExists()
        onNodeWithContentDescription("Clear filters").performScrollTo().performClick()

        assertEquals(listOf<LibraryEvent>(LibrarySearchEvent.FiltersPicked(LibraryFilters())), events)
    }

    @Test
    fun theGenresAreTheLibrarysAndApplyWhenThePickerCloses() = runComposeUiTest {
        show { page.copy(search = open(LibraryFilters(genres = setOf("Drama")))) }
        events.clear()

        onNodeWithContentDescription("Genres: Drama").performScrollTo().performClick()
        onNodeWithText("Tags").assertDoesNotExist()
        onNode(hasText("Drama") and inPicker()).performClick()
        onNodeWithText("Comedy").performClick()
        assertEquals(emptyList<LibraryEvent>(), events)
        onNodeWithText("Done").performClick()

        val filters = LibraryFilters(genres = setOf("Comedy"), excludedGenres = setOf("Drama"))
        assertEquals(listOf<LibraryEvent>(LibrarySearchEvent.FiltersPicked(filters)), events)
    }

    @Test
    fun withoutGenresThereIsNothingToPick() = runComposeUiTest {
        show { page.copy(search = open().copy(genres = persistentListOf())) }

        onNodeWithContentDescription("Genres").assertIsNotEnabled()
    }

    @Test
    fun nothingFoundSaysWhyAndClearsTheSearch() {
        val byFormat = LibraryFilters(formats = setOf(MediaFormat.OVA))
        val messages = mapOf(
            (MediaType.ANIME to LibrarySearch("zzz")) to "No anime matches ‘zzz’",
            (MediaType.MANGA to LibrarySearch("zzz", byFormat)) to "No manga matches ‘zzz’",
            (MediaType.ANIME to LibrarySearch(filters = byFormat)) to "No anime matches these filters",
            (MediaType.MANGA to LibrarySearch(filters = byFormat)) to "No manga matches these filters",
        )
        for ((shown, message) in messages) {
            val (type, search) = shown
            val text = TextFieldState(search.query)
            events.clear()
            runComposeUiTest {
                show(text) { page.copy(type = type, search = open(), content = found(search)) }
                onNodeWithText(message).assertIsDisplayed()

                onNodeWithText("Clear").performClick()
                waitForIdle()

                assertEquals("", text.text.toString())
                assertEquals(LibrarySearchEvent.Cleared, events.first { it !is LibrarySearchEvent.TextChanged })
            }
        }
    }

    private fun open(filters: LibraryFilters = LibraryFilters()) =
        LibrarySearchState(TestStart, newestYear = 2027, filters, persistentListOf("Comedy", "Drama", "Horror"))

    private fun found(search: LibrarySearch, vararg items: LibraryItem) =
        LibraryContent.Found(search, persistentListOf(*items))

    private fun item(id: Int, status: MediaListStatus) = LibraryItem(
        media = libraryRow(id, status).media,
        status = status,
        progress = 3,
        scoreRaw = 0,
        scoreFormat = ScoreFormat.POINT_10,
        titleLanguage = null,
        showStatus = true,
    )

    private fun inPicker() = hasAnyAncestor(isDialog())

    private fun ComposeUiTest.press(keys: KeyInjectionScope.() -> Unit) {
        // The tooltip of a focused button is a root of its own, after the screen's.
        onAllNodes(isRoot()).onFirst().performKeyInput(keys)
        waitForIdle()
    }

    /** As someone who clicks beside it. */
    private fun ComposeUiTest.closeMenu() {
        onAllNodes(isRoot()).onFirst().performMouseInput { click(bottomRight) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(text: TextFieldState? = null, state: () -> LibraryState) {
        setContent { Library(text, state) }
        waitForIdle()
    }

    @Composable
    private fun Library(text: TextFieldState? = null, state: () -> LibraryState) {
        val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
        DisposableEffect(dispatcher) {
            dispatcher?.addInput(escape)
            onDispose { dispatcher?.removeInput(escape) }
        }
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap()) {
                val onEvent = remember { { event: LibraryEvent -> events += event } }
                if (text == null) {
                    LibraryScreen(state(), onEvent)
                } else {
                    LibraryScreen(state(), onEvent, searchText = text)
                }
            }
        }
    }

    private companion object {
        const val FIELD = "library-search-field"
    }
}
