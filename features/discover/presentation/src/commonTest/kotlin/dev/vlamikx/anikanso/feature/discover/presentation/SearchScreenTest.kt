// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals

/** The search, on results that Paging loads. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class) // Compose's tests, and `setMain`.
class SearchScreenTest {

    private val events = mutableListOf<SearchEvent>()
    private val look = SearchLook(ListLayout.Compact, TitleLanguage.ROMAJI, StaffNameLanguage.ROMAJI)

    /** What the first page has, and whether it fails when it's asked for. */
    private var found: List<SearchResult> = (1..PAGE).map { SearchResult.Media(it - 1, media(it)) }
    private var failing = false

    /** Null while there is no second page, else whether it fails when it's asked for. */
    private var nextPageFailing: Boolean? = null

    /** The smoke test's flow, `.maestro/smoke.yaml`, waits for these tags, so they are spelled out here. */
    @Test
    fun theScreenHasTheTagsTheSmokeTestWaitsFor() = runPagedUiTest {
        show(SearchState(SearchType.ANIME, "title", look))

        onNodeWithTag("discover-search-screen").assertIsDisplayed()
        onNodeWithTag("discover-search-field").assertIsDisplayed()
        onAllNodesWithTag("discover-search-result").onFirst().assertIsDisplayed()
    }

    @Test
    fun withoutAQueryItSaysWhatItFinds() = runPagedUiTest {
        show(SearchState(SearchType.ANIME, query = "", look))

        onNodeWithText("Find anime, manga, characters, staff and studios").assertIsDisplayed()
        onNodeWithText("Title 1").assertDoesNotExist()
    }

    @Test
    fun aSearchThatFoundNothingSaysSo() = runPagedUiTest {
        found = emptyList()
        show(SearchState(SearchType.ANIME, "zzzz", look))

        onNodeWithText("No results").assertIsDisplayed()
    }

    @Test
    fun titlesHaveNoRank() = runPagedUiTest {
        show(SearchState(SearchType.ANIME, "title", look))

        onNodeWithText("Title 1").assertIsDisplayed()
        onNodeWithText("#1").assertDoesNotExist()
    }

    @Test
    fun peopleAreNamedInTheViewersLanguage() = runPagedUiTest {
        val name = PersonName(first = "Minato", last = "Shiosaki", full = "Minato Shiosaki", native = "潮崎 湊")
        found = listOf(SearchResult.Person(0, PersonCard(PersonKind.STAFF, 1, name)))
        show(SearchState(SearchType.STAFF, "minato", look))

        onNodeWithText("Shiosaki Minato").assertIsDisplayed()
    }

    @Test
    fun aStudioIsItsName() = runPagedUiTest {
        found = listOf(SearchResult.Person(0, PersonCard(PersonKind.STUDIO, 1, PersonName(full = "Kawauso Works"))))
        show(SearchState(SearchType.STUDIOS, "works", look))

        onNodeWithText("Kawauso Works").assertIsDisplayed()
    }

    @Test
    fun aSearchThatCannotLoadSaysWhyAndRetries() = runPagedUiTest {
        failing = true
        show(SearchState(SearchType.ANIME, "title", look))

        onNodeWithText("You’re offline").assertIsDisplayed()
        failing = false
        onNodeWithText("Retry").performClick()
        waitForIdle()

        onNodeWithText("Title 1").assertIsDisplayed()
    }

    @Test
    fun aNextPageThatCannotLoadIsRetriedAtTheEndOfTheList() = runPagedUiTest {
        nextPageFailing = true
        show(SearchState(SearchType.ANIME, "title", look))

        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Couldn’t load more"))
        nextPageFailing = false
        onNodeWithText("Retry").performClick()
        waitForIdle()

        onNodeWithText("Couldn’t load more").assertDoesNotExist()
        onNodeWithText("Title $PAGE").assertExists()
    }

    @Test
    fun theCloseButtonEmptiesTheFieldAndKeepsTheFocusInIt() = runPagedUiTest {
        show(SearchState(SearchType.ANIME, "title", look), text = "title")

        onNodeWithContentDescription("Clear").performClick()
        waitForIdle()

        assertEquals(listOf<SearchEvent>(SearchEvent.TextChanged("title"), SearchEvent.TextChanged("")), events)
        onNodeWithTag("discover-search-field").assertIsFocused()
        onNodeWithContentDescription("Clear").assertDoesNotExist()
    }

    @Test
    fun theChipsPickTheType() = runPagedUiTest {
        show(SearchState(SearchType.ANIME, "title", look))
        events.clear()

        onNodeWithText("Anime").assertIsSelected()
        onNodeWithText("Characters").assertIsNotSelected().performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.TypePicked(SearchType.CHARACTERS)), events)
    }

    @Test
    fun theArrowGoesBack() = runPagedUiTest {
        show(SearchState(SearchType.ANIME, look = look))
        events.clear()

        onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.BackClicked), events)
    }

    /** It opens in the field: type, search with Enter, pick a type, walk through the results, refresh and go back. */
    @Test
    fun theKeyboardAloneSearchesAndLeaves() = runPagedUiTest {
        show(SearchState(SearchType.ANIME, "title", look))
        onNodeWithTag("discover-search-field").assertIsFocused().performTextInput("title")
        waitForIdle()
        events.clear()

        press { pressKey(Key.Enter) }
        // Past the button that empties the field.
        press { repeat(2) { pressKey(Key.Tab) } }
        press { pressKey(Key.DirectionRight) }
        press { pressKey(Key.Enter) }
        onNodeWithText("Manga").assertIsFocused()
        // Past the other three chips.
        press { repeat(4) { pressKey(Key.Tab) } }
        press { repeat(3) { pressKey(Key.DirectionDown) } }
        // There are two columns.
        onNodeWithText("Title 7").assertIsFocused()
        press { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }
        press { withKeyDown(Key.AltLeft) { pressKey(Key.DirectionLeft) } }

        assertEquals(
            listOf(
                SearchEvent.Submitted("title"),
                SearchEvent.TypePicked(SearchType.MANGA),
                SearchEvent.Refresh,
                SearchEvent.BackClicked,
            ),
            events,
        )
    }

    /** The field has the focus from the start, and still these reach the app. */
    @Test
    fun theShortcutsWorkInTheField() = runPagedUiTest {
        show(SearchState(SearchType.ANIME, "title", look), text = "title")
        events.clear()

        press { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }
        press { withKeyDown(Key.AltLeft) { pressKey(Key.DirectionLeft) } }

        assertEquals(listOf(SearchEvent.Refresh, SearchEvent.BackClicked), events)
    }

    @Test
    fun theEndOfTheListIsReached() = runPagedUiTest {
        show(SearchState(SearchType.ANIME, "title", look))

        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Title $PAGE"))

        onNodeWithText("Title $PAGE").assertIsDisplayed()
    }

    /**
     * Paging gives the screen its items on the main dispatcher, which in the app is the thread that Compose runs on. Here
     * that is the test's own, so the two share a dispatcher, or the list would change while the test looks at it.
     */
    private fun runPagedUiTest(test: suspend ComposeUiTest.() -> Unit) {
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runComposeUiTest(ComposeUiTestConfig(effectContext = dispatcher), test)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun ComposeUiTest.press(keys: KeyInjectionScope.() -> Unit) {
        onRoot().performKeyInput(keys)
        waitForIdle()
    }

    private fun ComposeUiTest.show(state: SearchState, text: String = "") {
        val results = Pager(PagingConfig(pageSize = PAGE)) { Results() }.flow
        val field = TextFieldState(text)
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                KeyboardShortcutRoot(actions = emptyMap()) {
                    SearchScreen(results.collectAsLazyPagingItems(), state, onEvent = { events += it }, text = field)
                }
            }
        }
        waitForIdle()
    }

    private inner class Results : PagingSource<Int, SearchResult>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, SearchResult> = when {
            failing || (params.key != null && nextPageFailing == true) -> LoadResult.Error(AppError.Network())
            params.key != null -> LoadResult.Page(emptyList(), prevKey = null, nextKey = null)
            else -> LoadResult.Page(found, prevKey = null, nextKey = nextPageFailing?.let { 2 })
        }

        override fun getRefreshKey(state: PagingState<Int, SearchResult>): Int? = null
    }

    private companion object {
        /** More than fit in the window. */
        const val PAGE = 40
    }
}
