// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.FavouriteKind.ANIME
import dev.vlamikx.anikanso.core.model.FavouriteKind.STAFF
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesPage
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class FavouritesViewModelTest {

    private val session = FakeSession(SessionState.LoggedIn(viewerId = 7))
    private val repository = FakeFavouritesRepository()
    private val anime = page(PreviewFavouriteAnime.take(2).map { Favourite.Media(it) })
    private val staff = page(listOf(Favourite.Person(PersonCard(PersonKind.STAFF, 3, PersonName(full = "Staff")))))
    private val fresh = Cached.Content(anime, refreshing = false)
    private val loaded = FavouritesState.Viewer(content = anime.loaded())

    @Test
    fun aGuestSeesTheLoginCardAndNothingIsFetched() = runViewModelTest {
        val viewModel = viewModel(FakeSession())

        viewModel.onEvent(FavouritesEvent.Shown)
        viewModel.onEvent(FavouritesEvent.Refresh)
        runCurrent()

        assertEquals(FavouritesState.Guest, viewModel.state.value)
        assertEquals(emptyList(), repository.loads)
    }

    @Test
    fun itOpensOnTheAnime() = runViewModelTest {
        val viewModel = viewModel()

        viewModel.test {
            assertEquals(FavouritesState.Viewer(tab = ANIME), awaitState())
            viewModel.onEvent(FavouritesEvent.Shown)
            repository.emit(ANIME, Cached.Loading)
            assertEquals(FavouritesState.Viewer(content = FavouritesContent.Loading), awaitState())

            repository.emit(ANIME, fresh)

            assertEquals(loaded, awaitState())
        }
        assertEquals(listOf(ANIME to false), repository.loads)
    }

    @Test
    fun openingATabLoadsItsKindAndLeavesTheOther() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.onEvent(FavouritesEvent.TabPicked(STAFF))
        runCurrent()
        assertEquals(FavouritesState.Viewer(tab = STAFF), viewModel.state.value)
        repository.emit(STAFF, Cached.Content(staff, refreshing = false))
        // Too late for the tab that was left.
        repository.emit(ANIME, Cached.Loading)
        runCurrent()

        assertEquals(FavouritesState.Viewer(tab = STAFF, content = staff.loaded()), viewModel.state.value)
        assertEquals(listOf(ANIME to false, STAFF to false), repository.loads)

        viewModel.onEvent(FavouritesEvent.TabPicked(STAFF))
        runCurrent()
        assertEquals(2, repository.loads.size)
    }

    @Test
    fun comingBackChecksTheTabAgainUnlessItIsBeingFetched() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.onEvent(FavouritesEvent.Shown)
        runCurrent()
        assertEquals(2, repository.loads.size)

        repository.emit(ANIME, fresh.copy(refreshing = true))
        runCurrent()
        viewModel.onEvent(FavouritesEvent.Shown)
        runCurrent()
        assertEquals(2, repository.loads.size)
    }

    @Test
    fun aRefreshFetchesTheOpenKindAndShowsUntilItIsThere() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            assertEquals(loaded, awaitState())
            viewModel.onEvent(FavouritesEvent.Refresh)
            repository.emit(ANIME, fresh.copy(refreshing = true))
            assertEquals(loaded.copy(refreshing = true), awaitState())

            repository.emit(ANIME, fresh)

            assertEquals(loaded, awaitState())
        }
        assertEquals(listOf(ANIME to false, ANIME to true), repository.loads)
    }

    @Test
    fun aRefreshThatFailsKeepsTheTabAndSaysWhy() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            awaitState()
            viewModel.onEvent(FavouritesEvent.Refresh)
            repository.emit(ANIME, fresh.copy(refreshing = true))
            awaitState()

            repository.emit(ANIME, fresh.copy(failure = AppError.Network()))

            assertEquals(loaded, awaitState())
            assertEquals(FavouritesSideEffect.RefreshFailed(LoadFailure.Offline), awaitSideEffect())
        }
    }

    @Test
    fun theEndSaysHowTheRestIsGoing() = runViewModelTest {
        val some = anime.copy(isComplete = false)
        repository.emit(ANIME, Cached.Content(some, refreshing = true))
        val viewModel = shownViewModel()
        assertEquals(loaded.copy(content = some.loaded(ListEnd.LoadingMore)), viewModel.state.value)

        repository.emit(ANIME, Cached.Content(some, refreshing = false, failure = AppError.Network()))
        runCurrent()
        assertEquals(loaded.copy(content = some.loaded(ListEnd.LoadMoreFailed)), viewModel.state.value)

        viewModel.onEvent(FavouritesEvent.Retry)
        repository.emit(ANIME, fresh)
        runCurrent()
        assertEquals(loaded, viewModel.state.value)
        assertEquals(listOf(ANIME to false, ANIME to false), repository.loads)
    }

    @Test
    fun aKindWithNothingInItIsEmptyAndAFailureIsNot() = runViewModelTest {
        repository.emit(ANIME, Cached.Content(page(emptyList()), refreshing = false))
        val viewModel = shownViewModel()
        assertEquals(FavouritesContent.Empty, viewModel.content())

        repository.emit(ANIME, Cached.Failed(AppError.NotAnswering()))
        runCurrent()
        assertEquals(FavouritesContent.Failed(LoadFailure.NotAnswering), viewModel.content())
    }

    @Test
    fun aLapsedSessionShowsWhatIsStoredAndARefreshAsksToLogIn() = runViewModelTest {
        session.state.value = SessionState.Lapsed(viewerId = 7)
        val viewModel = viewModel()
        viewModel.onEvent(FavouritesEvent.Shown)
        runCurrent()
        assertEquals(FavouritesContent.Missing, viewModel.content())
        repository.stored.value = anime
        runCurrent()

        viewModel.test {
            val lapsed = loaded.copy(lapsed = true)
            assertEquals(lapsed, awaitState())
            viewModel.onEvent(FavouritesEvent.Refresh)
            assertEquals(lapsed.copy(refreshing = true), awaitState())
            assertEquals(FavouritesSideEffect.LogInToRefresh, awaitSideEffect())
            assertEquals(lapsed, awaitState())
        }
        assertEquals(emptyList(), repository.loads)
    }

    @Test
    fun aRefreshWhileTheFirstOnesAreFetchedEnds() = runViewModelTest {
        repository.emit(ANIME, Cached.Loading)
        val viewModel = shownViewModel()

        viewModel.test {
            val loading = awaitState()
            viewModel.onEvent(FavouritesEvent.Refresh)
            assertEquals(FavouritesState.Viewer(content = FavouritesContent.Loading, refreshing = true), awaitState())
            assertEquals(loading, awaitState())
        }
        assertEquals(1, repository.loads.size)
    }

    @Test
    fun aLogoutLeavesAGuestAndALoginLoadsTheTab() = runViewModelTest {
        val viewModel = shownViewModel()

        session.state.value = SessionState.Guest
        runCurrent()
        assertEquals(FavouritesState.Guest, viewModel.state.value)

        session.state.value = SessionState.LoggedIn(viewerId = 8)
        runCurrent()
        assertEquals(loaded, viewModel.state.value)
        assertEquals(2, repository.loads.size)
    }

    @Test
    fun tapsLeadOut() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            awaitState()
            viewModel.onEvent(FavouritesEvent.MediaClicked(1))
            assertEquals(FavouritesSideEffect.OpenMedia(1), awaitSideEffect())
            viewModel.onEvent(FavouritesEvent.PersonClicked(PersonKind.STUDIO, 2))
            assertEquals(FavouritesSideEffect.OpenPerson(PersonKind.STUDIO, 2), awaitSideEffect())
            viewModel.onEvent(FavouritesEvent.LogInClicked)
            assertEquals(FavouritesSideEffect.OpenLogin, awaitSideEffect())
            viewModel.onEvent(FavouritesEvent.BackClicked)
            assertEquals(FavouritesSideEffect.GoBack, awaitSideEffect())
        }
    }

    /** Favourites on screen with what the repository gives, which is fresh anime unless the test sent something else. */
    private suspend fun TestScope.shownViewModel(): FavouritesViewModel {
        if (!repository.hasAnswer(ANIME)) repository.emit(ANIME, fresh)
        return viewModel().also {
            it.onEvent(FavouritesEvent.Shown)
            runCurrent()
        }
    }

    private fun TestScope.viewModel(session: FakeSession = this@FavouritesViewModelTest.session) =
        favouritesViewModel(session, repository)

    private fun FavouritesViewModel.content() = (state.value as FavouritesState.Viewer).content

    private fun page(items: List<Favourite>) = FavouritesPage(
        items = items,
        isComplete = true,
        titleLanguage = TitleLanguage.ROMAJI,
        nameLanguage = StaffNameLanguage.ROMAJI,
    )

    private fun FavouritesPage.loaded(end: ListEnd = ListEnd.Nothing) =
        FavouritesContent.Loaded(items.toImmutableList(), end, titleLanguage, nameLanguage)
}
