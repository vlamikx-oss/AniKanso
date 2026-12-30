// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.profile.domain.StatsGenre
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.StatsList
import dev.vlamikx.anikanso.feature.profile.domain.StatsSort
import dev.vlamikx.anikanso.feature.profile.domain.inOverviewOrder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class StatsViewModelTest {

    private val session = FakeSession(SessionState.LoggedIn(viewerId = 7))
    private val repository = FakeProfileRepository(testViewer)
    private val fresh = Cached.Content(testStats, refreshing = false)
    private val page = StatsState.Viewer(MediaType.ANIME, overview = testOverview)

    @Test
    fun aGuestSeesTheLoginCardAndNothingIsFetched() = runViewModelTest {
        val viewModel = viewModel(FakeSession())

        viewModel.test {
            assertEquals(StatsState.Guest(MediaType.ANIME), awaitState())
            viewModel.onEvent(StatsEvent.Shown)
            viewModel.onEvent(StatsEvent.Refresh)
            runCurrent()
        }
        assertEquals(emptyList(), repository.loads)
    }

    @Test
    fun theStatsOfTheTypeTakeThePlaceOfThePlaceholders() = runViewModelTest {
        for ((type, stats) in mapOf(MediaType.ANIME to testStats.anime, MediaType.MANGA to testStats.manga)) {
            val viewModel = viewModel(type = type)

            assertEquals(StatsState.Viewer(type), viewModel.state.value)
            viewModel.onEvent(StatsEvent.Shown)
            repository.stats.emit(fresh)
            runCurrent()

            val overview = OverviewContent.Loaded(
                stats.inOverviewOrder(),
                bucketFormat = testStats.scoreFormat,
                scoreFormat = testViewer.scoreFormat,
            )
            assertEquals(StatsState.Viewer(type, overview = overview), viewModel.state.value)
        }
        assertEquals(listOf(false, false), repository.loads)
    }

    @Test
    fun theGroupsOfAChartAreInItsOrder() = runViewModelTest {
        val scores = listOf(90, 45, 70).map { StatsGroup(it, titles = 1, meanScore = it.toDouble(), amount = 0) }
        repository.stats.emit(fresh.copy(testStats.copy(anime = testStats.anime.copy(scores = scores))))

        val overview = assertIs<OverviewContent.Loaded>(shownViewModel().overview)

        assertEquals(listOf(45, 70, 90), overview.stats.scores.map { it.key })
    }

    @Test
    fun aTypeWithoutTitlesIsEmpty() = runViewModelTest {
        repository.stats.emit(fresh.copy(testStats.copy(anime = testStats.anime.copy(titles = 0))))

        assertEquals(OverviewContent.Empty, shownViewModel().overview)
    }

    @Test
    fun theMeansFollowANewScoreFormatWhileTheBucketsKeepTheirs() = runViewModelTest {
        val viewModel = shownViewModel()

        repository.viewer.value = testViewer.copy(scoreFormat = ScoreFormat.POINT_100)
        runCurrent()

        assertEquals(testOverview.copy(scoreFormat = ScoreFormat.POINT_100), viewModel.overview)
    }

    @Test
    fun comingBackChecksTheStatsAgainUnlessTheyAreBeingFetched() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.onEvent(StatsEvent.Shown)
        runCurrent()
        assertEquals(listOf(false, false), repository.loads)

        repository.stats.emit(fresh.copy(refreshing = true))
        runCurrent()
        viewModel.onEvent(StatsEvent.Shown)
        runCurrent()
        assertEquals(listOf(false, false), repository.loads)
    }

    @Test
    fun aRefreshShowsUntilTheNewStatsAreThere() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            assertEquals(page, awaitState())
            viewModel.onEvent(StatsEvent.Refresh)
            repository.stats.emit(fresh.copy(refreshing = true))
            assertEquals(page.copy(refreshing = true), awaitState())

            repository.stats.emit(fresh)

            assertEquals(page, awaitState())
        }
        assertEquals(listOf(false, true), repository.loads)
    }

    @Test
    fun aRefreshThatFailsKeepsTheStatsAndSaysWhy() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            awaitState()
            viewModel.onEvent(StatsEvent.Refresh)
            repository.stats.emit(fresh.copy(refreshing = true))
            awaitState()

            repository.stats.emit(fresh.copy(failure = AppError.Network()))

            assertEquals(page, awaitState())
            assertEquals(StatsSideEffect.RefreshFailed(LoadFailure.Offline), awaitSideEffect())
        }
    }

    @Test
    fun aFailureNobodyAskedForIsSilent() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            assertEquals(page, awaitState())
            repository.stats.emit(fresh.copy(failure = AppError.Network()))
            runCurrent()
        }
    }

    @Test
    fun aFailureWithNothingStoredIsShownAndCanBeRetried() = runViewModelTest {
        repository.stats.emit(Cached.Failed(AppError.NotAnswering()))
        val viewModel = shownViewModel()
        assertEquals(OverviewContent.Failed(LoadFailure.NotAnswering), viewModel.overview)

        viewModel.onEvent(StatsEvent.Retry)
        repository.stats.emit(fresh)
        runCurrent()

        assertEquals(page, viewModel.state.value)
        assertEquals(listOf(false, false), repository.loads)
    }

    @Test
    fun aLapsedSessionShowsWhatIsStoredAndFetchesNothing() = runViewModelTest {
        session.state.value = SessionState.Lapsed(viewerId = 7)
        assertEquals(OverviewContent.Missing, shownViewModel().overview)

        repository.stored.value = testStats
        val viewModel = shownViewModel()

        assertEquals(page.copy(lapsed = true), viewModel.state.value)
        assertEquals(emptyList(), repository.loads)
    }

    @Test
    fun aRefreshWhileLapsedAsksToLogIn() = runViewModelTest {
        session.state.value = SessionState.Lapsed(viewerId = 7)
        repository.stored.value = testStats
        val viewModel = shownViewModel()

        viewModel.test {
            val lapsed = page.copy(lapsed = true)
            assertEquals(lapsed, awaitState())
            viewModel.onEvent(StatsEvent.Refresh)

            assertEquals(lapsed.copy(refreshing = true), awaitState())
            assertEquals(StatsSideEffect.LogInToRefresh, awaitSideEffect())
            assertEquals(lapsed, awaitState())
        }
        assertEquals(emptyList(), repository.loads)
    }

    @Test
    fun aRefreshOfTheFirstStatsWaitsForNoOthers() = runViewModelTest {
        repository.stats.emit(Cached.Loading)
        val viewModel = shownViewModel()

        viewModel.test {
            val loading = StatsState.Viewer(MediaType.ANIME)
            assertEquals(loading, awaitState())
            viewModel.onEvent(StatsEvent.Refresh)
            assertEquals(loading.copy(refreshing = true), awaitState())
            assertEquals(loading, awaitState())
        }
        assertEquals(listOf(false), repository.loads)
    }

    @Test
    fun theStatsStayWhenTheSessionLapsesAndGoWithALogout() = runViewModelTest {
        val viewModel = shownViewModel()
        repository.stored.value = testStats

        session.state.value = SessionState.Lapsed(viewerId = 7)
        runCurrent()
        assertEquals(page.copy(lapsed = true), viewModel.state.value)

        session.state.value = SessionState.Guest
        runCurrent()
        assertEquals(StatsState.Guest(MediaType.ANIME), viewModel.state.value)

        session.state.value = SessionState.LoggedIn(viewerId = 8)
        runCurrent()
        assertEquals(page, viewModel.state.value)
        assertEquals(listOf(false, false), repository.loads)
    }

    @Test
    fun theTabAndTheSortStayWhileTheStatsChange() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.onEvent(StatsEvent.TabPicked(StatsList.TAGS))
        viewModel.onEvent(StatsEvent.SortPicked(StatsSort.AMOUNT))
        val picked = page.copy(list = StatsList.TAGS, sort = StatsSort.AMOUNT)
        assertEquals(picked, viewModel.state.value)

        viewModel.onEvent(StatsEvent.Refresh)
        repository.stats.emit(fresh)
        runCurrent()
        assertEquals(picked, viewModel.state.value)

        repository.stored.value = testStats
        session.state.value = SessionState.Lapsed(viewerId = 7)
        runCurrent()
        assertEquals(picked.copy(lapsed = true), viewModel.state.value)

        viewModel.onEvent(StatsEvent.TabPicked(null))
        assertEquals(picked.copy(lapsed = true, list = null), viewModel.state.value)
    }

    @Test
    fun anItemOpensAmongTheTitlesOfTheType() = runViewModelTest {
        val viewModel = viewModel(type = MediaType.MANGA)

        viewModel.test {
            awaitState()
            viewModel.onEvent(StatsEvent.ItemClicked(StatsGenre("Drama")))
            assertEquals(StatsSideEffect.OpenItem(MediaType.MANGA, StatsGenre("Drama")), awaitSideEffect())
        }
    }

    @Test
    fun theButtonsLeadOut() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            awaitState()
            viewModel.onEvent(StatsEvent.LogInClicked)
            assertEquals(StatsSideEffect.OpenLogin, awaitSideEffect())
            viewModel.onEvent(StatsEvent.BackClicked)
            assertEquals(StatsSideEffect.GoBack, awaitSideEffect())
        }
    }

    private fun viewModel(session: FakeSession = this.session, type: MediaType = MediaType.ANIME) =
        StatsViewModel(type, session, repository)

    /** The Stats on screen with what the repository gives, which is [fresh] unless the test sent something else. */
    private suspend fun TestScope.shownViewModel(): StatsViewModel {
        if (repository.stats.replayCache.isEmpty()) repository.stats.emit(fresh)
        return viewModel().also {
            it.onEvent(StatsEvent.Shown)
            runCurrent()
        }
    }

    private val StatsViewModel.overview get() = assertIs<StatsState.Viewer>(state.value).overview
}
