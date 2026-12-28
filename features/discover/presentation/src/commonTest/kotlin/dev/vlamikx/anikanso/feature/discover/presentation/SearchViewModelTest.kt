// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.saveable.SaverScope
import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.designsystem.component.GenreAndTagOptions
import dev.vlamikx.anikanso.core.designsystem.component.TagGroup
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.discover.domain.Country
import dev.vlamikx.anikanso.feature.discover.domain.GenresAndTags
import dev.vlamikx.anikanso.feature.discover.domain.LibraryFilter
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SearchRequest
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.discover.domain.SearchSort
import dev.vlamikx.anikanso.feature.discover.domain.TagCategory
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** When a search is sent, on the virtual clock, and what it does to the one before it. */
@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent` and `advanceTimeBy`.
class SearchViewModelTest {

    private val repository = FakeDiscoverRepository()
    private val settings = FakeDeviceSettings()
    private val session = FakeSession()
    private var start = SearchStart(SearchType.ANIME)
    private var now = TestStart

    /** On the clock of the running test. */
    private lateinit var viewModel: SearchViewModel

    @Test
    fun aSearchIsSentWhenTheTypingStopsFor400Milliseconds() = runSearchTest {
        type("co")
        advanceTimeBy(399.milliseconds)
        type("cow")
        advanceTimeBy(400.milliseconds)
        assertEquals(emptyList(), repository.searches)

        runCurrent()
        assertEquals(listOf(SearchRequest(SearchType.ANIME, "cow")), repository.searches)
    }

    @Test
    fun aLetterAloneIsNotSearchedFor() = runSearchTest {
        type("c")
        advanceTimeBy(1_000.milliseconds)
        viewModel.onEvent(SearchEvent.Submitted(" c "))
        advanceTimeBy(1_000.milliseconds)

        assertEquals(emptyList(), repository.searches)
        assertEquals("", viewModel.state.value.query)
    }

    @Test
    fun enterSearchesAtOnceAndOnlyOnce() = runSearchTest {
        type("cowboy")
        viewModel.onEvent(SearchEvent.Submitted("cowboy"))
        runCurrent()
        assertEquals(listOf(SearchRequest(SearchType.ANIME, "cowboy")), repository.searches)

        advanceTimeBy(1_000.milliseconds)
        assertEquals(1, repository.searches.size)
    }

    @Test
    fun aNewerSearchEndsTheOneBeforeIt() = runSearchTest {
        search("cow")
        assertEquals(listOf(SearchRequest(SearchType.ANIME, "cow")), repository.openSearches)

        search("cowboy")

        assertEquals(listOf(SearchRequest(SearchType.ANIME, "cowboy")), repository.openSearches)
        assertEquals(2, repository.searches.size)
    }

    @Test
    fun clearingTheFieldEndsTheSearchAtOnce() = runSearchTest {
        search("cowboy")

        type("")
        runCurrent()

        assertEquals("", viewModel.state.value.query)
        assertEquals(emptyList(), repository.openSearches)
    }

    /** Nor does it when the field reports the text it still has, as after the screen was recreated. */
    @Test
    fun aSpaceMakesNoOtherSearch() = runSearchTest {
        search("cowboy bebop")

        type("cowboy  bebop ")
        advanceTimeBy(1_000.milliseconds)
        type("cowboy bebop")
        advanceTimeBy(1_000.milliseconds)

        assertEquals(listOf(SearchRequest(SearchType.ANIME, "cowboy bebop")), repository.searches)
    }

    @Test
    fun anotherTypeKeepsTheQueryAndSearchesAtOnce() = runSearchTest {
        search("kana")

        viewModel.onEvent(SearchEvent.TypePicked(SearchType.STAFF))
        runCurrent()

        assertEquals(
            listOf(SearchRequest(SearchType.ANIME, "kana"), SearchRequest(SearchType.STAFF, "kana")),
            repository.searches,
        )
        assertEquals(listOf(SearchRequest(SearchType.STAFF, "kana")), repository.openSearches)
    }

    @Test
    fun anotherTypeTakesWhatIsStillBeingTypedWithIt() = runSearchTest {
        type("kana")
        viewModel.onEvent(SearchEvent.TypePicked(SearchType.STAFF))
        advanceTimeBy(1_000.milliseconds)

        assertEquals(listOf(SearchRequest(SearchType.STAFF, "kana")), repository.searches)
    }

    @Test
    fun anotherTypeWithoutAQuerySearchesForNothing() = runSearchTest {
        viewModel.onEvent(SearchEvent.TypePicked(SearchType.STUDIOS))
        advanceTimeBy(1_000.milliseconds)

        assertEquals(SearchType.STUDIOS, viewModel.state.value.type)
        assertEquals(emptyList(), repository.searches)
    }

    /** The option may change before the next search has read it, so that one can't know what is still on screen. */
    @Test
    fun turningAdultContentOffTakesAwayWhatAnEarlierSearchFound() = runTestedViewModel {
        repository.showAdult.value = true
        showsAfterTheNextSearch(expected = emptyList()) { repository.showAdult.value = false }
    }

    /** An empty list between two searches would flicker while someone types. */
    @Test
    fun whatAnEarlierSearchFoundOtherwiseStaysUntilTheNextOneAnswers() = runTestedViewModel {
        showsAfterTheNextSearch(expected = listOf(earlier)) {}
    }

    /** The results on screen while the next search still reads its own, once [change] was made along with it. */
    private suspend fun TestScope.showsAfterTheNextSearch(expected: List<SearchResult>, change: () -> Unit) {
        repository.found.value = PagingData.from(listOf(earlier))
        viewModel.onEvent(SearchEvent.Submitted("title"))

        showPaged(viewModel.results) {
            runUntilIdle()
            assertEquals(listOf(earlier), items)

            repository.searchesAnswer = false
            viewModel.onEvent(SearchEvent.Submitted("another"))
            change()
            runUntilIdle()

            assertEquals("another", viewModel.state.value.query)
            assertEquals(expected, items)
        }
    }

    @Test
    fun theResultsAreWhatTheRepositoryFinds() = runTestedViewModel {
        val found = listOf(SearchResult.Media(0, media(7)), SearchResult.Media(1, media(7)))
        repository.found.value = PagingData.from(found)
        viewModel.onEvent(SearchEvent.Submitted("title"))

        showPaged(viewModel.results) {
            runUntilIdle()
            assertEquals<List<SearchResult>>(found, items)
        }
    }

    @Test
    fun itsLookFollowsTheSettingsAndTheViewer() = runTestedViewModel {
        settings.listLayout.value = ListLayout.Compact

        viewModel.test {
            assertEquals(SearchState(SearchType.ANIME, newestYear = 2027), awaitState())
            assertEquals(
                SearchLook(ListLayout.Compact, TitleLanguage.ENGLISH, StaffNameLanguage.ROMAJI_WESTERN),
                awaitState().look,
            )

            repository.staffNameLanguage.value = StaffNameLanguage.NATIVE
            assertEquals(StaffNameLanguage.NATIVE, awaitState().look?.nameLanguage)
        }
    }

    @Test
    fun aRefreshReloadsTheResultsAndSaysWhyItFailed() = runSearchTest {
        search("cowboy")

        viewModel.onEvent(SearchEvent.Refresh)
        assertEquals(true, viewModel.state.value.refreshing)
        assertEquals(SearchSideEffect.ReloadResults, viewModel.sideEffects.first())
        repository.searchRefreshed(AppError.NotAnswering())

        assertEquals(false, viewModel.state.value.refreshing)
        assertEquals(SearchSideEffect.RefreshFailed(LoadFailure.NotAnswering), viewModel.sideEffects.first())
    }

    /** As from the snackbar of a refresh that failed, which outlives the search it was for. */
    @Test
    fun aRefreshWithNothingToSearchForDoesNothing() = runSearchTest {
        search("cowboy")
        type("")
        runCurrent()

        viewModel.onEvent(SearchEvent.Refresh)

        assertEquals(false, viewModel.state.value.refreshing)
    }

    @Test
    fun anotherSearchIsNoLongerARefresh() = runSearchTest {
        search("cowboy")
        viewModel.onEvent(SearchEvent.Refresh)

        search("cowboy bebop")

        assertEquals(false, viewModel.state.value.refreshing)
    }

    /** The screen itself says why the first results couldn't be loaded. */
    @Test
    fun aSearchThatFailsWithoutARefreshNeedsNoSnackbar() = runTestedViewModel {
        viewModel.test {
            awaitState()
            awaitState()
            viewModel.results.launchIn(backgroundScope)
            viewModel.onEvent(SearchEvent.Submitted("cowboy"))
            awaitState()
            runCurrent()

            repository.searchRefreshed(AppError.Network())
            runCurrent()
        }
    }

    @Test
    fun aTitleOpensItsDetails() = runTestedViewModel {
        viewModel.onEvent(SearchEvent.MediaClicked(7))

        assertEquals(SearchSideEffect.OpenMedia(7), viewModel.sideEffects.first())
    }

    @Test
    fun aPersonOpensTheirPage() = runTestedViewModel {
        viewModel.onEvent(SearchEvent.PersonClicked(PersonKind.STAFF, 3))

        assertEquals(SearchSideEffect.OpenPerson(PersonKind.STAFF, 3), viewModel.sideEffects.first())
    }

    @Test
    fun backGoesBack() = runTestedViewModel {
        viewModel.onEvent(SearchEvent.BackClicked)

        assertEquals(SearchSideEffect.GoBack, viewModel.sideEffects.first())
    }

    @Test
    fun aFilterFindsTheMostPopularWithoutAQueryAndAtOnce() = runSearchTest {
        viewModel.onEvent(SearchEvent.FiltersPicked(Tv))
        runCurrent()

        assertEquals(listOf(media(filters = Tv, sort = SearchSort.POPULARITY)), repository.searches)
        assertEquals(true, viewModel.state.value.isFiltered)
    }

    @Test
    fun withAQueryTheBestMatchComesFirstWhateverTheFilters() = runSearchTest {
        viewModel.onEvent(SearchEvent.FiltersPicked(Tv))
        search("cowboy")
        type("")
        runCurrent()

        assertEquals(
            listOf(
                media(filters = Tv, sort = SearchSort.POPULARITY),
                media("cowboy", Tv, SearchSort.RELEVANCE),
                media(filters = Tv, sort = SearchSort.POPULARITY),
            ),
            repository.searches,
        )
    }

    @Test
    fun aFilterChangeTakesWhatIsStillBeingTypedWithIt() = runSearchTest {
        type("cowboy")
        viewModel.onEvent(SearchEvent.FiltersPicked(Tv))
        advanceTimeBy(1_000.milliseconds)

        assertEquals(listOf(media("cowboy", Tv, SearchSort.RELEVANCE)), repository.searches)
    }

    @Test
    fun aPickedSortStaysWithAndWithoutAQuery() = runSearchTest {
        viewModel.onEvent(SearchEvent.FiltersPicked(Tv))
        viewModel.onEvent(SearchEvent.SortPicked(SearchSort.SCORE))
        runCurrent()
        search("cowboy")

        assertEquals(
            listOf(media(filters = Tv, sort = SearchSort.SCORE), media("cowboy", Tv, SearchSort.SCORE)),
            repository.searches,
        )
    }

    /** Without a query it is Popularity already, so it asks for nothing new. */
    @Test
    fun aPickedRelevanceIsPopularityUntilThereIsAQuery() = runSearchTest {
        viewModel.onEvent(SearchEvent.FiltersPicked(Tv))
        runCurrent()
        viewModel.onEvent(SearchEvent.SortPicked(SearchSort.RELEVANCE))
        runCurrent()
        assertEquals(1, repository.searches.size)

        search("cowboy")

        assertEquals(media("cowboy", Tv, SearchSort.RELEVANCE), repository.searches.last())
    }

    @Test
    fun aSortAloneFindsNothing() = runSearchTest {
        viewModel.onEvent(SearchEvent.SortPicked(SearchSort.SCORE))
        runCurrent()

        assertEquals(emptyList(), repository.searches)
        assertEquals(SearchSort.SCORE, viewModel.state.value.sort)
        assertEquals(false, viewModel.state.value.isFiltered)
    }

    @Test
    fun clearingTheFiltersKeepsTheSortAndEndsASearchWithoutAQuery() = runSearchTest {
        viewModel.onEvent(SearchEvent.SortPicked(SearchSort.SCORE))
        viewModel.onEvent(SearchEvent.FiltersPicked(Tv))
        runCurrent()

        viewModel.onEvent(SearchEvent.FiltersPicked(SearchFilters()))
        runCurrent()

        assertEquals(null, viewModel.state.value.request)
        assertEquals(SearchSort.SCORE, viewModel.state.value.sort)
        assertEquals(emptyList(), repository.openSearches)
    }

    @Test
    fun peopleHaveNoFiltersAndKeepThemForTheWayBack() = runSearchTest {
        viewModel.onEvent(SearchEvent.SortPicked(SearchSort.SCORE))
        viewModel.onEvent(SearchEvent.FiltersPicked(Tv))
        viewModel.onEvent(SearchEvent.TypePicked(SearchType.STAFF))
        runCurrent()
        assertEquals(null, viewModel.state.value.request)
        assertEquals(false, viewModel.state.value.isFiltered)

        search("kana")
        assertEquals(listOf(SearchRequest(SearchType.STAFF, "kana")), repository.openSearches)

        viewModel.onEvent(SearchEvent.TypePicked(SearchType.ANIME))
        runCurrent()
        assertEquals(listOf(media("kana", Tv, SearchSort.SCORE)), repository.openSearches)
    }

    @Test
    fun theFormatClearsBetweenAnimeAndMangaAndTheRestStays() = runSearchTest {
        val filters = Tv.copy(fromYear = 2010, genres = setOf("Drama"))
        for (between in listOf(emptyList(), listOf(SearchType.STUDIOS))) {
            viewModel.onEvent(SearchEvent.TypePicked(SearchType.ANIME))
            viewModel.onEvent(SearchEvent.FiltersPicked(filters))

            (between + SearchType.MANGA).forEach { viewModel.onEvent(SearchEvent.TypePicked(it)) }

            assertEquals(SearchFilters(fromYear = 2010, genres = setOf("Drama")), viewModel.state.value.filters)
        }
    }

    @Test
    fun aGenreIsSearchedForAsItOpens() {
        start = SearchStart(SearchType.ANIME, filters = SearchFilters(genres = setOf("Drama")))
        runSearchTest {
            val request = media(filters = SearchFilters(genres = setOf("Drama")), sort = SearchSort.POPULARITY)
            assertEquals(listOf(request), repository.searches)

            // The empty field reports its text as the screen opens.
            type("")
            advanceTimeBy(1_000.milliseconds)
            assertEquals(1, repository.searches.size)
        }
    }

    /** As after the system ended the app: never for the filters alone first. */
    @Test
    fun aSearchThatIsOpenedAgainAsksOnceForAllOfIt() {
        start = SearchStart(SearchType.ANIME, "cowboy", Tv)
        runSearchTest {
            type("cowboy")
            advanceTimeBy(1_000.milliseconds)

            assertEquals(listOf(media("cowboy", Tv, SearchSort.RELEVANCE)), repository.searches)
        }
    }

    @Test
    fun aRefreshWorksOnFiltersAloneToo() = runSearchTest {
        viewModel.onEvent(SearchEvent.FiltersPicked(Tv))
        viewModel.onEvent(SearchEvent.Refresh)

        assertEquals(true, viewModel.state.value.refreshing)
        assertEquals(SearchSideEffect.ReloadResults, viewModel.sideEffects.first())
    }

    @Test
    fun theGenresAndTagsAreAskedForOnceAndWhenThePickerOpens() = runTestedViewModel {
        runCurrent()
        assertEquals(0, repository.genreLoads)

        viewModel.onEvent(SearchEvent.GenresAndTagsNeeded)
        runCurrent()
        // Closed and opened again before they are there.
        viewModel.onEvent(SearchEvent.GenresAndTagsNeeded)
        repository.genresAndTags.emit(Cached.Content(Found, refreshing = false))
        runCurrent()
        viewModel.onEvent(SearchEvent.GenresAndTagsNeeded)
        runCurrent()

        assertEquals(1, repository.genreLoads)
        val options = GenreAndTagOptions(
            genres = persistentListOf("Comedy", "Drama"),
            // Only the first dash is between two categories.
            tags = persistentListOf(TagGroup("Theme · Sci-Fi-Mecha", persistentListOf("Real Robot"))),
        )
        assertEquals(GenresAndTagsState.Loaded(options), viewModel.state.value.genresAndTags)
    }

    @Test
    fun genresThatFailAreAskedForAgain() = runTestedViewModel {
        viewModel.onEvent(SearchEvent.GenresAndTagsNeeded)
        repository.genresAndTags.emit(Cached.Failed(AppError.Network()))
        runCurrent()
        assertEquals(GenresAndTagsState.Failed(LoadFailure.Offline), viewModel.state.value.genresAndTags)

        viewModel.onEvent(SearchEvent.GenresAndTagsNeeded)
        repository.genresAndTags.emit(Cached.Loading)
        runCurrent()

        assertEquals(2, repository.genreLoads)
        assertEquals(GenresAndTagsState.Loading, viewModel.state.value.genresAndTags)
    }

    @Test
    fun whatIsExcludedIsAFilterToo() = runSearchTest {
        val filters = SearchFilters(excludedGenres = setOf("Drama"), excludedTags = setOf("Food"))
        viewModel.onEvent(SearchEvent.FiltersPicked(filters))
        runCurrent()

        assertEquals(listOf(media(filters = filters, sort = SearchSort.POPULARITY)), repository.searches)
        assertEquals(true, viewModel.state.value.isFiltered)
    }

    /** In the test's time zone the year is over: next year is the one after the year that UTC still has. */
    @Test
    fun theYearsEndWithTheNextOneWhereTheDeviceIs() {
        now = Instant.parse("2026-12-31T18:00:00Z")
        runTestedViewModel { assertEquals(2028, viewModel.state.value.newestYear) }
    }

    @Test
    fun whatIsPickedSurvivesTheEndOfTheApp() {
        val starts = listOf(
            SearchStart(SearchType.STAFF),
            SearchStart(
                SearchType.MANGA,
                "cowboy bebop",
                SearchFilters(
                    formats = setOf(MediaFormat.MANGA, MediaFormat.NOVEL),
                    statuses = setOf(MediaStatus.HIATUS),
                    fromYear = 1999,
                    toYear = 2004,
                    genres = setOf("Drama", "Slice of Life"),
                    tags = setOf("Food"),
                    excludedGenres = setOf("Horror"),
                    excludedTags = setOf("Ghost", "Space"),
                    country = Country.CHINA,
                    library = LibraryFilter.HIDE,
                ),
                SearchSort.TITLE,
            ),
        )

        for (start in starts) {
            val saved = with(SearchStart.Saver) { SaverScope { true }.save(start) }
            assertEquals(start, SearchStart.Saver.restore(checkNotNull(saved)))
        }
    }

    /** It stays set, so that it filters again after the next login. */
    @Test
    fun theLibraryFilterWorksOnlyWhileAniListKnowsTheViewer() {
        val filters = SearchFilters(library = LibraryFilter.ONLY)
        start = SearchStart(SearchType.ANIME, "kana", filters)
        session.state.value = SessionState.LoggedIn(viewerId = 7)
        runSearchTest {
            assertEquals(true, viewModel.state.value.canFilterByLibrary)
            assertEquals(listOf(SearchRequest(SearchType.ANIME, "kana", filters)), repository.openSearches)
            viewModel.onEvent(SearchEvent.Refresh)
            runCurrent()

            session.state.value = SessionState.Lapsed(viewerId = 7)
            runCurrent()

            assertEquals(false, viewModel.state.value.canFilterByLibrary)
            assertEquals(false, viewModel.state.value.isFiltered)
            assertEquals(false, viewModel.state.value.refreshing)
            assertEquals(listOf(SearchRequest(SearchType.ANIME, "kana")), repository.openSearches)

            session.state.value = SessionState.LoggedIn(viewerId = 7)
            runCurrent()
            assertEquals(listOf(SearchRequest(SearchType.ANIME, "kana", filters)), repository.openSearches)
        }
    }

    /** Alone it filters nothing, so there is nothing to search for. */
    @Test
    fun aGuestsLinkCanNotFilterByALibrary() {
        start = SearchStart(SearchType.ANIME, filters = SearchFilters(library = LibraryFilter.ONLY))
        runSearchTest {
            assertEquals(null, viewModel.state.value.request)
            assertEquals(emptyList(), repository.searches)
        }
    }

    private fun runTestedViewModel(test: suspend TestScope.() -> Unit) = runViewModelTest {
        val library = libraryOf(repository, session)
        viewModel = SearchViewModel(start, repository, settings, testClock(now), TestTimeZoneProvider, library)
        test()
    }

    /** With the results on screen: nobody asks AniList for ones that aren't. */
    private fun runSearchTest(test: suspend TestScope.() -> Unit) = runTestedViewModel {
        viewModel.results.launchIn(backgroundScope)
        runCurrent()
        test()
    }

    private fun media(query: String = "", filters: SearchFilters = SearchFilters(), sort: SearchSort) =
        SearchRequest(SearchType.ANIME, query, filters, sort)

    private fun type(text: String) = viewModel.onEvent(SearchEvent.TextChanged(text))

    private fun TestScope.search(text: String) {
        type(text)
        advanceTimeBy(400.milliseconds)
        runCurrent()
    }

    private companion object {
        val earlier = SearchResult.Media(0, media(7))
        val Tv = SearchFilters(formats = setOf(MediaFormat.TV))
        val Found = GenresAndTags(
            genres = listOf("Comedy", "Drama"),
            tags = listOf(TagCategory("Theme-Sci-Fi-Mecha", listOf("Real Robot"))),
        )
    }
}
