// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.component.GenreAndTagOptions
import dev.vlamikx.anikanso.core.designsystem.component.TagGroup
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.Country
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.feature.discover.domain.LibraryFilter
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.discover.domain.SearchSort
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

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
        show(state(SearchType.ANIME, "title"))

        onNodeWithTag("discover-search-screen").assertIsDisplayed()
        onNodeWithTag("discover-search-field").assertIsDisplayed()
        onAllNodesWithTag("discover-search-result").onFirst().assertIsDisplayed()
    }

    @Test
    fun withoutAQueryItSaysWhatItFinds() = runPagedUiTest {
        show(state(SearchType.ANIME, ""))

        onNodeWithText("Find anime, manga, characters, staff and studios").assertIsDisplayed()
        onNodeWithText("Title 1").assertDoesNotExist()
    }

    @Test
    fun aSearchThatFoundNothingSaysSo() = runPagedUiTest {
        found = emptyList()
        show(state(SearchType.ANIME, "zzzz"))

        onNodeWithText("No results").assertIsDisplayed()
    }

    @Test
    fun aTitleOpens() = runPagedUiTest {
        show(state(SearchType.ANIME, "title"))
        events.clear()

        onNodeWithText("Title 1").performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.MediaClicked(1)), events)
    }

    @Test
    fun titlesHaveNoRank() = runPagedUiTest {
        show(state(SearchType.ANIME, "title"))

        onNodeWithText("Title 1").assertIsDisplayed()
        onNodeWithText("#1").assertDoesNotExist()
    }

    @Test
    fun peopleAreNamedInTheViewersLanguage() = runPagedUiTest {
        val name = PersonName(first = "Minato", last = "Shiosaki", full = "Minato Shiosaki", native = "潮崎 湊")
        found = listOf(SearchResult.Person(0, PersonCard(PersonKind.STAFF, 1, name)))
        show(state(SearchType.STAFF, "minato"))

        onNodeWithText("Shiosaki Minato").assertIsDisplayed()
    }

    @Test
    fun aCharacterAStaffMemberAndAStudioOpen() = runPagedUiTest {
        found = PersonKind.entries.mapIndexed { position, kind ->
            val name = "Person $position"
            SearchResult.Person(position, PersonCard(kind, 7, PersonName(first = name, full = name)))
        }
        show(state(SearchType.CHARACTERS, "person"))

        for (position in PersonKind.entries.indices) onNodeWithText("Person $position").performClick()

        assertEquals<List<SearchEvent>>(
            PersonKind.entries.map { SearchEvent.PersonClicked(it, 7) },
            events.filterNot { it is SearchEvent.TextChanged },
        )
    }

    @Test
    fun aStudioIsItsName() = runPagedUiTest {
        found = listOf(SearchResult.Person(0, PersonCard(PersonKind.STUDIO, 1, PersonName(full = "Kawauso Works"))))
        show(state(SearchType.STUDIOS, "works"))

        onNodeWithText("Kawauso Works").assertIsDisplayed()
    }

    @Test
    fun aSearchThatCannotLoadSaysWhyAndRetries() = runPagedUiTest {
        failing = true
        show(state(SearchType.ANIME, "title"))

        onNodeWithText("You’re offline").assertIsDisplayed()
        failing = false
        onNodeWithText("Retry").performClick()
        waitForIdle()

        onNodeWithText("Title 1").assertIsDisplayed()
    }

    @Test
    fun aNextPageThatCannotLoadIsRetriedAtTheEndOfTheList() = runPagedUiTest {
        nextPageFailing = true
        show(state(SearchType.ANIME, "title"))

        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Couldn’t load more"))
        nextPageFailing = false
        onNodeWithText("Retry").performClick()
        waitForIdle()

        onNodeWithText("Couldn’t load more").assertDoesNotExist()
        onNodeWithText("Title $PAGE").assertExists()
    }

    @Test
    fun theCloseButtonEmptiesTheFieldAndKeepsTheFocusInIt() = runPagedUiTest {
        show(state(SearchType.ANIME, "title"), text = "title")

        onNodeWithContentDescription("Clear").performClick()
        waitForIdle()

        assertEquals(listOf<SearchEvent>(SearchEvent.TextChanged("title"), SearchEvent.TextChanged("")), events)
        onNodeWithTag("discover-search-field").assertIsFocused()
        onNodeWithContentDescription("Clear").assertDoesNotExist()
    }

    @Test
    fun theChipsPickTheType() = runPagedUiTest {
        show(state(SearchType.ANIME, "title"))
        events.clear()

        onNodeWithText("Anime").assertIsSelected()
        onNodeWithText("Characters").assertIsNotSelected().performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.TypePicked(SearchType.CHARACTERS)), events)
    }

    @Test
    fun anUnsetFilterShowsItsNameAndTheSortItsValue() = runPagedUiTest {
        show(state(SearchType.ANIME, "title"))

        for (chip in listOf("Sort: Relevance", "Format", "Status", "Year", "Genres & tags", "Country")) {
            onNodeWithContentDescription(chip).assertExists()
        }
        onNodeWithContentDescription("Clear filters").assertDoesNotExist()
    }

    @Test
    fun aSetFilterShowsItsValueAndCanBeCleared() = runPagedUiTest {
        val filters = SearchFilters(
            formats = setOf(MediaFormat.MOVIE, MediaFormat.TV),
            statuses = setOf(MediaStatus.NOT_YET_RELEASED),
            fromYear = 2010,
            toYear = 2019,
            genres = setOf("Drama"),
            tags = setOf("Food"),
            country = Country.SOUTH_KOREA,
        )
        show(state(SearchType.ANIME, filters = filters))
        events.clear()

        val chips = listOf(
            "Sort: Popularity",
            "Format: TV, Movie",
            "Status: Not yet released",
            "Year: 2010–2019",
            "Genres & tags: Drama, Food",
            "Country: South Korea",
        )
        for (chip in chips) onNodeWithContentDescription(chip).assertExists()
        // It finds something without a query.
        onNodeWithText("Title 1").assertIsDisplayed()

        onNodeWithContentDescription("Clear filters").performScrollTo().performClick()
        assertEquals(listOf<SearchEvent>(SearchEvent.FiltersPicked(SearchFilters())), events)
    }

    @Test
    fun aViewerFiltersByTheirLibrary() = runPagedUiTest {
        val filters = SearchFilters(library = LibraryFilter.HIDE)
        show(state(SearchType.ANIME, filters = filters).copy(canFilterByLibrary = true))
        events.clear()

        onNodeWithContentDescription("In my Library: Hide my titles").performScrollTo().performClick()
        onNodeWithText("Only my titles").performClick()

        val only = SearchFilters(library = LibraryFilter.ONLY)
        assertEquals(listOf<SearchEvent>(SearchEvent.FiltersPicked(only)), events)
    }

    @Test
    fun withoutAViewerThereIsNoLibraryFilter() = runPagedUiTest {
        show(state(SearchType.ANIME, filters = SearchFilters(library = LibraryFilter.HIDE)))

        onNodeWithContentDescription("Country").assertExists()
        onNodeWithContentDescription("In my Library", substring = true).assertDoesNotExist()
        onNodeWithContentDescription("Clear filters").assertDoesNotExist()
    }

    /** A card, unlike the portrait of a person, has the status and the menu. */
    @Test
    fun aFoundTitleShowsItsStatusAndHasTheMenu() = runPagedUiTest {
        val library = ViewerLibrary(persistentMapOf(1 to MediaListStatus.PAUSED))
        show(state(SearchType.ANIME, "title").copy(library = library))
        events.clear()

        onNode(hasText("Title 1") and hasText("Paused")).performMouseInput { rightClick() }
        onNodeWithText("Edit entry").performClick()

        assertEquals(listOf<SearchEvent>(MediaMenuEvent.EditEntryClicked(mediaId = 1)), events)
    }

    @Test
    fun peopleHaveNoFilters() = runPagedUiTest {
        show(state(SearchType.STAFF, filters = SearchFilters(country = Country.JAPAN)))

        onNodeWithTag("discover-search-filters").assertDoesNotExist()
        onNodeWithText("Type at least two letters.").assertIsDisplayed()
    }

    @Test
    fun aSortAndACountryApplyAtOnce() = runPagedUiTest {
        show(state(SearchType.ANIME, "title"))
        events.clear()

        onNodeWithContentDescription("Sort: Relevance").performClick()
        onNodeWithText("Title A–Z").performClick()
        onNodeWithContentDescription("Country").performScrollTo().performClick()
        onNodeWithText("Taiwan").performClick()

        assertEquals(
            listOf(
                SearchEvent.SortPicked(SearchSort.TITLE),
                SearchEvent.FiltersPicked(SearchFilters(country = Country.TAIWAN)),
            ),
            events,
        )
        onNodeWithText("Taiwan").assertDoesNotExist()
    }

    @Test
    fun aCountryIsTurnedOffWithAny() = runPagedUiTest {
        show(state(SearchType.ANIME, filters = SearchFilters(country = Country.JAPAN)))
        events.clear()

        onNodeWithContentDescription("Country: Japan").performScrollTo().performClick()
        onNodeWithText("Any").performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.FiltersPicked(SearchFilters())), events)
    }

    @Test
    fun formatsApplyTogetherWhenTheMenuCloses() = runPagedUiTest {
        show(state(SearchType.MANGA, "title"))
        events.clear()

        onNodeWithContentDescription("Format").performClick()
        onNodeWithText("Novel").performClick()
        onNodeWithText("One Shot").performClick()
        assertEquals(emptyList(), events)
        closeMenu()

        val filters = SearchFilters(formats = setOf(MediaFormat.NOVEL, MediaFormat.ONE_SHOT))
        assertEquals(listOf<SearchEvent>(SearchEvent.FiltersPicked(filters)), events)
    }

    /** The first year takes the last one along when it passes it. */
    @Test
    fun theYearsApplyTogetherWhenTheMenuCloses() = runPagedUiTest {
        show(state(SearchType.ANIME, filters = SearchFilters(toYear = 2023)))
        events.clear()

        onNodeWithContentDescription("Year: Until 2023").performClick()
        val from = hasAnyAncestor(hasContentDescription("From"))
        onNode(hasText("2025") and from).performClick()
        assertEquals(emptyList(), events)
        closeMenu()

        val filters = SearchFilters(fromYear = 2025, toYear = 2025)
        assertEquals(listOf<SearchEvent>(SearchEvent.FiltersPicked(filters)), events)
    }

    /** Such as from a link. On a narrow window its chip is beyond the edge. */
    @Test
    fun aGenreItOpensWithIsScrolledTo() = runPagedUiTest {
        show(
            state(SearchType.ANIME, filters = SearchFilters(genres = setOf("Drama"))),
            focusField = false,
            width = 320.dp,
        )

        onNodeWithContentDescription("Genres & tags: Drama").assertIsDisplayed()
        onNodeWithContentDescription("Sort: Popularity").assertIsNotDisplayed()
    }

    @Test
    fun theArrowKeysMoveBetweenTheYearLists() = runPagedUiTest {
        show(state(SearchType.ANIME))

        onNodeWithContentDescription("Year").performClick()
        pressInMenu {
            repeat(2) { pressKey(Key.DirectionDown) }
            pressKey(Key.DirectionRight)
        }
        onNode(hasText("2027") and hasAnyAncestor(hasContentDescription("To"))).assertIsFocused()
        pressInMenu { pressKey(Key.DirectionLeft) }
        onNode(hasText("2027") and hasAnyAncestor(hasContentDescription("From"))).assertIsFocused()
    }

    @Test
    fun thePickerAsksForItsGenresAndItsPicksApplyWhenItCloses() = runPagedUiTest {
        show(state(SearchType.ANIME, filters = SearchFilters(genres = setOf("Drama"), fromYear = 2020)))
        events.clear()

        openPicker("Genres & tags: Drama")
        assertEquals(listOf<SearchEvent>(SearchEvent.GenresAndTagsNeeded), events)
        onNodeWithText("Drama").performClick()
        onNodeWithText("Tags").performClick()
        onNodeWithText("Food").performClick()
        events.clear()
        onNodeWithText("Done").performClick()

        val filters = SearchFilters(tags = setOf("Food"), excludedGenres = setOf("Drama"), fromYear = 2020)
        assertEquals(listOf<SearchEvent>(SearchEvent.FiltersPicked(filters)), events)
        onNodeWithText("Food").assertDoesNotExist()
    }

    @Test
    fun aPickerThatClosesAsItOpenedAppliesNothing() = runPagedUiTest {
        show(state(SearchType.ANIME, filters = SearchFilters(genres = setOf("Drama"))))

        openPicker("Genres & tags: Drama")
        events.clear()
        repeat(3) { onNodeWithText("Drama").performClick() }
        onNodeWithText("Done").performClick()

        assertEquals(emptyList(), events)
    }

    @Test
    fun theChipShowsWhatIsExcludedBehindAMinus() = runPagedUiTest {
        val filters = SearchFilters(
            genres = setOf("Drama"),
            tags = setOf("Food"),
            excludedGenres = setOf("Horror"),
            excludedTags = setOf("Ghost"),
        )
        show(state(SearchType.ANIME, filters = filters))

        onNodeWithContentDescription("Genres & tags: Drama, Food, −Horror, −Ghost").assertExists()
    }

    @Test
    fun genresThatCannotLoadSayWhyAndRetry() = runPagedUiTest {
        show(state(SearchType.ANIME).copy(genresAndTags = GenresAndTagsState.Failed(LoadFailure.Offline)))

        openPicker("Genres & tags")
        events.clear()
        onNodeWithText("You’re offline").assertIsDisplayed()
        onNodeWithText("Retry").performClick()
        waitForIdle()

        assertEquals(listOf<SearchEvent>(SearchEvent.GenresAndTagsNeeded), events)
    }

    @Test
    fun genresThatWaitForAniListSayForHowLong() = runPagedUiTest {
        val waiting = state(SearchType.ANIME).copy(genresAndTags = GenresAndTagsState.Loading)
        show(waiting, wait = 42.seconds)

        openPicker("Genres & tags")

        onNodeWithText("AniList asked us to wait · 0:42").assertIsDisplayed()
    }

    /** Open it, exclude the second genre, close it, and be back where it was opened. */
    @Test
    fun theKeyboardAloneExcludesAGenre() = runPagedUiTest {
        show(state(SearchType.ANIME, "title"), text = "title")

        // Past the button that empties the field, the types, the sort and three filters.
        press { repeat(11) { pressKey(Key.Tab) } }
        onNodeWithContentDescription("Genres & tags").assertIsFocused()
        press { pressKey(Key.Enter) }
        waitForIdle()
        events.clear()
        // Done, the two tabs and the field are before the genres.
        pressInPicker { repeat(6) { pressKey(Key.Tab) } }
        onNodeWithText("Drama").assertIsFocused()
        pressInPicker { repeat(2) { pressKey(Key.Enter) } }
        // Escape reaches a dialog through the window, as it does a menu. This goes back to Done.
        pressInPicker { withKeyDown(Key.ShiftLeft) { repeat(5) { pressKey(Key.Tab) } } }
        pressInPicker { pressKey(Key.Enter) }

        val filters = SearchFilters(excludedGenres = setOf("Drama"))
        assertEquals(listOf<SearchEvent>(SearchEvent.FiltersPicked(filters)), events)
        onNodeWithContentDescription("Genres & tags").assertIsFocused()
    }

    @Test
    fun noResultsOffersToClearTheFiltersThatAreSet() = runPagedUiTest {
        found = emptyList()
        show(state(SearchType.ANIME, "zzzz", SearchFilters(fromYear = 2020)))
        events.clear()

        onNodeWithText("Clear filters").performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.FiltersPicked(SearchFilters())), events)
    }

    @Test
    fun noResultsWithoutFiltersHasNothingToClear() = runPagedUiTest {
        found = emptyList()
        show(state(SearchType.ANIME, "zzzz"))

        onNodeWithText("Clear filters").assertDoesNotExist()
    }

    @Test
    fun theKeyboardAlonePicksFormats() = runPagedUiTest {
        show(state(SearchType.MANGA, "title"), text = "title")
        events.clear()

        // Past the button that empties the field, the types and the sort.
        press { repeat(8) { pressKey(Key.Tab) } }
        onNodeWithContentDescription("Format").assertIsFocused()
        press { pressKey(Key.Enter) }
        pressInMenu { repeat(2) { pressKey(Key.DirectionDown) } }
        onNodeWithText("Novel").assertIsFocused()
        pressInMenu { pressKey(Key.Enter) }
        // Escape reaches a menu through the window, which there is none of here.
        closeMenu()

        val filters = SearchFilters(formats = setOf(MediaFormat.NOVEL))
        assertEquals(listOf<SearchEvent>(SearchEvent.FiltersPicked(filters)), events)
        onNodeWithContentDescription("Format").assertIsFocused()
    }

    @Test
    fun theArrowGoesBack() = runPagedUiTest {
        show(state(SearchType.ANIME))
        events.clear()

        onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.BackClicked), events)
    }

    /** It opens in the field: type, search with Enter, pick a type, walk through the results, refresh and go back. */
    @Test
    fun theKeyboardAloneSearchesAndLeaves() = runPagedUiTest {
        show(state(SearchType.ANIME, "title"))
        onNodeWithTag("discover-search-field").assertIsFocused().performTextInput("title")
        waitForIdle()
        events.clear()

        press { pressKey(Key.Enter) }
        // Past the button that empties the field.
        press { repeat(2) { pressKey(Key.Tab) } }
        press { pressKey(Key.DirectionRight) }
        press { pressKey(Key.Enter) }
        onNodeWithText("Manga").assertIsFocused()
        // Past the other three types, the sort and the five filters.
        press { repeat(10) { pressKey(Key.Tab) } }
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
        show(state(SearchType.ANIME, "title"), text = "title")
        events.clear()

        press { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }
        press { withKeyDown(Key.AltLeft) { pressKey(Key.DirectionLeft) } }

        assertEquals(listOf(SearchEvent.Refresh, SearchEvent.BackClicked), events)
    }

    @Test
    fun ctrlFReturnsToTheField() = runPagedUiTest {
        show(state(SearchType.ANIME, "title"), text = "title")
        onNodeWithText("Manga").requestFocus()
        onNodeWithTag("discover-search-field").assertIsNotFocused()

        press { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }

        onNodeWithTag("discover-search-field").assertIsFocused()
    }

    @Test
    fun theEndOfTheListIsReached() = runPagedUiTest {
        show(state(SearchType.ANIME, "title"))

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
        // The tooltip of a focused chip is a root of its own, after the screen's.
        onAllNodes(isRoot()).onFirst().performKeyInput(keys)
        waitForIdle()
    }

    private fun ComposeUiTest.pressInMenu(keys: KeyInjectionScope.() -> Unit) {
        onNode(isPopup() and hasAnyDescendant(isToggleable() or isSelectable())).performKeyInput(keys)
        waitForIdle()
    }

    private fun ComposeUiTest.openPicker(chip: String) {
        onNodeWithContentDescription(chip).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.pressInPicker(keys: KeyInjectionScope.() -> Unit) {
        onNode(isDialog()).performKeyInput(keys)
        waitForIdle()
    }

    /** As someone who clicks beside it. */
    private fun ComposeUiTest.closeMenu() {
        onAllNodes(isRoot()).onFirst().performMouseInput { click(bottomRight) }
        waitForIdle()
    }

    private fun state(type: SearchType, query: String = "", filters: SearchFilters = SearchFilters()) = SearchState(
        type,
        newestYear = 2027,
        query,
        filters,
        look = look,
        genresAndTags = GenresAndTagsState.Loaded(Options),
    )

    private fun ComposeUiTest.show(
        state: SearchState,
        text: String = "",
        focusField: Boolean = true,
        width: Dp = Dp.Unspecified,
        wait: Duration? = null,
    ) {
        val results = Pager(PagingConfig(pageSize = PAGE)) { Results() }.flow
        val field = TextFieldState(text)
        val countdown = flowOf(wait)
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                CompositionLocalProvider(LocalAniListCountdown provides countdown) {
                    KeyboardShortcutRoot(actions = emptyMap()) {
                        SearchScreen(
                            results.collectAsLazyPagingItems(),
                            state,
                            onEvent = { events += it },
                            modifier = Modifier.width(width),
                            text = field,
                            focusField = focusField,
                        )
                    }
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
        val Options = GenreAndTagOptions(
            genres = persistentListOf("Comedy", "Drama", "Horror"),
            tags = persistentListOf(TagGroup("Theme · Arts", persistentListOf("Food"))),
        )

        /** More than fit in the window. */
        const val PAGE = 40
    }
}
