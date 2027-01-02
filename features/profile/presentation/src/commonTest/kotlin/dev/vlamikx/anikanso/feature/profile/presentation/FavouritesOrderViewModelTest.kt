// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.FavouriteKind.ANIME
import dev.vlamikx.anikanso.core.model.FavouriteKind.MANGA
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.FakeConnectivity
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.HeartTaps
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesPage
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesRepository
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.edit_order_failed
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Putting a tab of Favourites in order. */
@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class FavouritesOrderViewModelTest {

    private val session = FakeSession(SessionState.LoggedIn(viewerId = 7))
    private val repository = FakeFavouritesRepository()
    private val connectivity = FakeConnectivity()
    private val posted = mutableListOf<AppMessage>()
    private val titles = PreviewFavouriteAnime.take(3).map { Favourite.Media(it) }

    @Test
    fun allOfTheTabAreFetchedFirst() = runViewModelTest {
        val viewModel = shownViewModel()
        repository.fetch = CompletableDeferred()

        viewModel.onEvent(FavouritesEvent.EditOrderClicked)
        runCurrent()
        assertIs<EditOrder.Loading>(viewModel.order())
        // One more than was known.
        val all = PreviewFavouriteAnime.take(4).map { Favourite.Media(it) }
        repository.stored.value = page(all)
        repository.fetch.complete(Result.success(Unit))
        runCurrent()

        assertEquals(listOf(ANIME), repository.fetches)
        assertEquals<List<Favourite>>(all, assertIs<EditOrder.Editing>(viewModel.order()).items)
    }

    @Test
    fun doneSavesTheWholeOrderOnceAndShowsItAtOnce() = runViewModelTest {
        val viewModel = editingViewModel()

        viewModel.onEvent(FavouritesEvent.OrderChanged(titles.reversed().toImmutableList()))
        runCurrent()
        assertEquals(emptyList(), repository.orders)
        viewModel.onEvent(FavouritesEvent.OrderDone)
        runCurrent()

        assertEquals(listOf(ANIME to listOf(2, 1, 0)), repository.orders)
        assertNull(viewModel.order())
        assertEquals<List<Favourite>>(
            titles.reversed(),
            assertIs<FavouritesContent.Loaded>(viewModel.viewer().content).items,
        )
        assertEquals(emptyList(), posted)
    }

    @Test
    fun doneWithTheOldOrderSavesNothing() = runViewModelTest {
        val viewModel = editingViewModel()

        // There and back again.
        viewModel.onEvent(FavouritesEvent.OrderChanged(titles.reversed().toImmutableList()))
        viewModel.onEvent(FavouritesEvent.OrderChanged(titles.toImmutableList()))
        viewModel.onEvent(FavouritesEvent.OrderDone)
        runCurrent()

        assertNull(viewModel.order())
        assertEquals(emptyList(), repository.orders)
    }

    @Test
    fun cancelForgetsTheOrder() = runViewModelTest {
        val viewModel = editingViewModel()

        viewModel.onEvent(FavouritesEvent.OrderChanged(titles.reversed().toImmutableList()))
        viewModel.onEvent(FavouritesEvent.OrderCancelled)
        runCurrent()

        assertNull(viewModel.order())
        assertEquals<List<Favourite>>(titles, assertIs<FavouritesContent.Loaded>(viewModel.viewer().content).items)
        assertEquals(emptyList(), repository.orders)
    }

    @Test
    fun aFailureSaysSoAndRetrySavesTheSameOrder() = runViewModelTest {
        val viewModel = editingViewModel()
        repository.orderResult = Result.failure(AppError.NotAnswering())

        viewModel.onEvent(FavouritesEvent.OrderChanged(titles.reversed().toImmutableList()))
        viewModel.onEvent(FavouritesEvent.OrderDone)
        runCurrent()
        val message = posted.single()
        assertEquals(MessageText.Plain(Res.string.edit_order_failed), message.text)
        message.action?.run()
        runCurrent()

        assertEquals(List(2) { ANIME to listOf(2, 1, 0) }, repository.orders)
    }

    /** The repository tells only what changed, and nothing did when an order fails at once. */
    @Test
    fun aFailureShowsTheOldOrderAgain() = runViewModelTest {
        val viewModel = editingViewModel()
        repository.orderResult = Result.failure(AppError.NotAnswering())

        viewModel.onEvent(FavouritesEvent.OrderChanged(titles.reversed().toImmutableList()))
        viewModel.onEvent(FavouritesEvent.OrderDone)
        runCurrent()

        val content = assertIs<FavouritesContent.Loaded>(viewModel.viewer().content)
        assertEquals<List<Favourite>>(titles, content.items)
    }

    @Test
    fun theOfferToRetryEndsWhenTheOrderIsEditedAgain() = runViewModelTest {
        val viewModel = editingViewModel()
        repository.orderResult = Result.failure(AppError.NotAnswering())
        viewModel.onEvent(FavouritesEvent.OrderChanged(titles.reversed().toImmutableList()))
        viewModel.onEvent(FavouritesEvent.OrderDone)
        runCurrent()
        assertEquals(true, posted.single().owner?.isActive)

        viewModel.onEvent(FavouritesEvent.EditOrderClicked)
        runCurrent()

        assertEquals(false, posted.single().owner?.isActive)
    }

    /** The Session lapses before the answer is here. */
    @Test
    fun aTokenThatIsRefusedByTheFetchAsksToLogIn() = runViewModelTest {
        val viewModel = shownViewModel()
        repository.fetch = CompletableDeferred()
        viewModel.onEvent(FavouritesEvent.EditOrderClicked)
        runCurrent()

        session.state.value = SessionState.Lapsed(viewerId = 7)
        runCurrent()
        repository.fetch.complete(Result.failure(AppError.TokenRefused()))
        runCurrent()

        assertNull(viewModel.order())
        assertEquals(FavouritesSideEffect.LogInToSave, viewModel.sideEffects.first())
    }

    @Test
    fun otherTabsAndARefreshWaitUntilTheOrderIsDone() = runViewModelTest {
        val viewModel = editingViewModel()

        viewModel.onEvent(FavouritesEvent.TabPicked(MANGA))
        viewModel.onEvent(FavouritesEvent.Refresh)
        runCurrent()

        assertEquals(ANIME, viewModel.viewer().tab)
        assertEquals(false, viewModel.viewer().refreshing)
        assertEquals(listOf(ANIME to false), repository.loads)
    }

    @Test
    fun anotherTabStopsTheFetchForTheOrder() = runViewModelTest {
        val viewModel = shownViewModel()
        repository.fetch = CompletableDeferred()
        viewModel.onEvent(FavouritesEvent.EditOrderClicked)
        runCurrent()

        viewModel.onEvent(FavouritesEvent.TabPicked(MANGA))
        repository.fetch.complete(Result.success(Unit))
        runCurrent()

        assertEquals(MANGA, viewModel.viewer().tab)
        assertNull(viewModel.order())
    }

    @Test
    fun aFetchThatFailsSaysWhy() = runViewModelTest {
        val viewModel = shownViewModel()
        repository.fetch = CompletableDeferred(Result.failure(AppError.NotAnswering()))

        viewModel.onEvent(FavouritesEvent.EditOrderClicked)
        runCurrent()

        assertNull(viewModel.order())
        assertEquals(FavouritesSideEffect.EditOrderFailed(LoadFailure.NotAnswering), viewModel.sideEffects.first())
    }

    @Test
    fun aLapsedSessionAsksToLogInAndFetchesNothing() = runViewModelTest {
        session.state.value = SessionState.Lapsed(viewerId = 7)
        val viewModel = shownViewModel()

        viewModel.onEvent(FavouritesEvent.EditOrderClicked)
        runCurrent()

        assertNull(viewModel.order())
        assertEquals(FavouritesSideEffect.LogInToSave, viewModel.sideEffects.first())
        assertEquals(emptyList(), repository.fetches)
    }

    /** The order is still there after the login. */
    @Test
    fun aSessionThatLapsesMeanwhileKeepsTheOrderUntilTheLogin() = runViewModelTest {
        val viewModel = editingViewModel()
        viewModel.onEvent(FavouritesEvent.OrderChanged(titles.reversed().toImmutableList()))
        session.state.value = SessionState.Lapsed(viewerId = 7)
        runCurrent()

        viewModel.onEvent(FavouritesEvent.OrderDone)
        runCurrent()
        assertEquals(FavouritesSideEffect.LogInToSave, viewModel.sideEffects.first())
        assertEquals(emptyList(), repository.orders)
        session.state.value = SessionState.LoggedIn(viewerId = 7)
        runCurrent()
        viewModel.onEvent(FavouritesEvent.OrderDone)
        runCurrent()

        assertEquals(listOf(ANIME to listOf(2, 1, 0)), repository.orders)
    }

    @Test
    fun aTokenThatIsRefusedOnTheWayAsksToLogIn() = runViewModelTest {
        val viewModel = editingViewModel()
        repository.orderResult = Result.failure(AppError.TokenRefused())

        viewModel.onEvent(FavouritesEvent.OrderChanged(titles.reversed().toImmutableList()))
        viewModel.onEvent(FavouritesEvent.OrderDone)
        runCurrent()

        assertEquals(FavouritesSideEffect.LogInToSave, viewModel.sideEffects.first())
        assertEquals(emptyList(), posted)
    }

    @Test
    fun anotherViewerDoesNotGetTheOrder() = runViewModelTest {
        val viewModel = editingViewModel()

        session.state.value = SessionState.LoggedIn(viewerId = 8)
        runCurrent()

        assertNull(viewModel.order())
    }

    @Test
    fun offlineNothingStartsAndAnOrderWaitsForTheNetwork() = runViewModelTest {
        connectivity.online.value = false
        val viewModel = shownViewModel()
        viewModel.onEvent(FavouritesEvent.EditOrderClicked)
        runCurrent()
        assertEquals(false, viewModel.viewer().isOnline)
        assertNull(viewModel.order())
        assertEquals(emptyList(), repository.fetches)

        connectivity.online.value = true
        runCurrent()
        viewModel.onEvent(FavouritesEvent.EditOrderClicked)
        runCurrent()
        viewModel.onEvent(FavouritesEvent.OrderChanged(titles.reversed().toImmutableList()))
        connectivity.online.value = false
        runCurrent()
        viewModel.onEvent(FavouritesEvent.OrderDone)
        runCurrent()

        assertIs<EditOrder.Editing>(viewModel.order())
        assertEquals(emptyList(), repository.orders)
    }

    private suspend fun TestScope.shownViewModel(): FavouritesViewModel {
        repository.emit(ANIME, Cached.Content(page(titles), refreshing = false))
        repository.stored.value = page(titles)
        return favouritesViewModel(session, repository, connectivity, posted).also {
            it.onEvent(FavouritesEvent.Shown)
            runCurrent()
        }
    }

    private suspend fun TestScope.editingViewModel(): FavouritesViewModel = shownViewModel().also {
        it.onEvent(FavouritesEvent.EditOrderClicked)
        runCurrent()
        assertIs<EditOrder.Editing>(it.order())
    }

    private fun FavouritesViewModel.viewer() = assertIs<FavouritesState.Viewer>(state.value)

    private fun FavouritesViewModel.order() = viewer().order

    private fun page(items: List<Favourite>) =
        FavouritesPage(items, isComplete = true, TitleLanguage.ROMAJI, StaffNameLanguage.ROMAJI)
}

/** The ViewModel, whose failures to save end up in [posted]. */
internal fun TestScope.favouritesViewModel(
    session: FakeSession,
    repository: FavouritesRepository,
    connectivity: FakeConnectivity = FakeConnectivity(),
    posted: MutableList<AppMessage> = mutableListOf(),
) = FavouritesViewModel(
    session,
    repository,
    connectivity,
    HeartTaps({ posted += it }, TestDispatcherProvider(StandardTestDispatcher(testScheduler))) {
        session.state.value is SessionState.Lapsed
    },
)
