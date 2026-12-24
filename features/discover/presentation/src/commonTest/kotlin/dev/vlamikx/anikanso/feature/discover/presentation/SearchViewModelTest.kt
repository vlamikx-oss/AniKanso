// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.paging.LoadState
import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

/** When a search is sent, on the virtual clock, and what it does to the one before it. */
@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent` and `advanceTimeBy`.
class SearchViewModelTest {

    private val repository = FakeDiscoverRepository()
    private val settings = FakeDeviceSettings()
    private val viewModel by lazy { SearchViewModel(SearchType.ANIME, repository, settings) }

    @Test
    fun aSearchIsSentWhenTheTypingStopsFor400Milliseconds() = runSearchTest {
        type("co")
        advanceTimeBy(399.milliseconds)
        type("cow")
        advanceTimeBy(400.milliseconds)
        assertEquals(emptyList(), repository.searches)

        runCurrent()
        assertEquals(listOf(SearchType.ANIME to "cow"), repository.searches)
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
        assertEquals(listOf(SearchType.ANIME to "cowboy"), repository.searches)

        advanceTimeBy(1_000.milliseconds)
        assertEquals(1, repository.searches.size)
    }

    @Test
    fun aNewerSearchEndsTheOneBeforeIt() = runSearchTest {
        search("cow")
        assertEquals(listOf(SearchType.ANIME to "cow"), repository.openSearches)

        search("cowboy")

        assertEquals(listOf(SearchType.ANIME to "cowboy"), repository.openSearches)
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

        assertEquals(listOf(SearchType.ANIME to "cowboy bebop"), repository.searches)
    }

    @Test
    fun anotherTypeKeepsTheQueryAndSearchesAtOnce() = runSearchTest {
        search("kana")

        viewModel.onEvent(SearchEvent.TypePicked(SearchType.STAFF))
        runCurrent()

        assertEquals(listOf(SearchType.ANIME to "kana", SearchType.STAFF to "kana"), repository.searches)
        assertEquals(listOf(SearchType.STAFF to "kana"), repository.openSearches)
    }

    @Test
    fun anotherTypeTakesWhatIsStillBeingTypedWithIt() = runSearchTest {
        type("kana")
        viewModel.onEvent(SearchEvent.TypePicked(SearchType.STAFF))
        advanceTimeBy(1_000.milliseconds)

        assertEquals(listOf(SearchType.STAFF to "kana"), repository.searches)
    }

    @Test
    fun anotherTypeWithoutAQuerySearchesForNothing() = runSearchTest {
        viewModel.onEvent(SearchEvent.TypePicked(SearchType.STUDIOS))
        advanceTimeBy(1_000.milliseconds)

        assertEquals(SearchType.STUDIOS, viewModel.state.value.type)
        assertEquals(emptyList(), repository.searches)
    }

    /** Adult content may be turned off before the next search has read anything, and it wouldn't know of these. */
    @Test
    fun whatTheSearchBeforeFoundIsGoneBeforeTheNextOneAnswers() = runViewModelTest {
        repository.found.value = PagingData.from(listOf(SearchResult.Media(0, media(7))))
        viewModel.onEvent(SearchEvent.Submitted("title"))

        showPaged(viewModel.results) {
            runUntilIdle()
            assertEquals(1, items.size)

            repository.searchesAnswer = false
            viewModel.onEvent(SearchEvent.Submitted("another"))
            runUntilIdle()
            assertEquals(emptyList(), items)
            assertEquals(LoadState.Loading, loadStates.refresh)

            repository.searchesAnswer = true
            viewModel.onEvent(SearchEvent.TypePicked(SearchType.MANGA))
            runUntilIdle()
            assertEquals(1, items.size)
        }
    }

    @Test
    fun theResultsAreWhatTheRepositoryFinds() = runViewModelTest {
        val found = listOf(SearchResult.Media(0, media(7)), SearchResult.Media(1, media(7)))
        repository.found.value = PagingData.from(found)
        viewModel.onEvent(SearchEvent.Submitted("title"))

        showPaged(viewModel.results) {
            runUntilIdle()
            assertEquals<List<SearchResult>>(found, items)
        }
    }

    @Test
    fun itsLookFollowsTheSettingsAndTheViewer() = runViewModelTest {
        settings.listLayout.value = ListLayout.Compact

        viewModel.test {
            assertEquals(SearchState(SearchType.ANIME), awaitState())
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
    fun aSearchThatFailsWithoutARefreshNeedsNoSnackbar() = runViewModelTest {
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
    fun backGoesBack() = runViewModelTest {
        viewModel.onEvent(SearchEvent.BackClicked)

        assertEquals(SearchSideEffect.GoBack, viewModel.sideEffects.first())
    }

    /** With the results on screen: nobody asks AniList for ones that aren't. */
    private fun runSearchTest(test: suspend TestScope.() -> Unit) = runViewModelTest {
        viewModel.results.launchIn(backgroundScope)
        runCurrent()
        test()
    }

    private fun type(text: String) = viewModel.onEvent(SearchEvent.TextChanged(text))

    private fun TestScope.search(text: String) {
        type(text)
        advanceTimeBy(400.milliseconds)
        runCurrent()
    }
}
