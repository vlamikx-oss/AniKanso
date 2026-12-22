// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import dev.vlamikx.anikanso.feature.discover.domain.ChartTitles
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class DiscoverViewModelTest {

    private val repository = FakeDiscoverRepository()
    private val viewModel by lazy { DiscoverViewModel(repository) }

    @Test
    fun aRowLoadsOnceItIsOnScreen() = runViewModelTest {
        viewModel.test {
            assertEquals(showing(RowContent.Loading), awaitState())
            runCurrent()
            assertEquals(emptyList(), repository.loads)

            viewModel.onEvent(TrendingOnScreen)
            repository.rows.emit(Cached.Content(titles(first), refreshing = false))

            assertEquals(showing(loaded(first)), awaitState())
            assertEquals(listOf(false), repository.loads)
        }
    }

    @Test
    fun aRowThatComesBackOnScreenIsCheckedAgain() = runViewModelTest {
        openWith(Cached.Content(titles(first), refreshing = false))

        viewModel.onEvent(TrendingOnScreen)
        runCurrent()
        assertEquals(listOf(false), repository.loads)

        viewModel.onEvent(DiscoverEvent.RowsOnScreen(emptySet()))
        viewModel.onEvent(TrendingOnScreen)
        runCurrent()
        assertEquals(listOf(false, false), repository.loads)
    }

    @Test
    fun aRowSaysWhyItFailedAndRetries() = runViewModelTest {
        openWith(Cached.Failed(AppError.Network()))
        assertEquals(showing(RowContent.Failed(LoadFailure.Offline)), viewModel.state.value)

        viewModel.onEvent(DiscoverEvent.Retry(Chart.TRENDING_ANIME))
        repository.rows.emit(Cached.Loading)
        runCurrent()
        assertEquals(showing(RowContent.Loading), viewModel.state.value)
        // A second tap while it loads asks for nothing.
        viewModel.onEvent(DiscoverEvent.Retry(Chart.TRENDING_ANIME))
        runCurrent()

        assertEquals(listOf(false, true), repository.loads)
    }

    @Test
    fun aChartWithNothingInItFailed() = runViewModelTest {
        openWith(Cached.Content(titles(), refreshing = false))

        assertEquals(showing(RowContent.Failed(LoadFailure.Other)), viewModel.state.value)

        viewModel.onEvent(DiscoverEvent.Retry(Chart.TRENDING_ANIME))
        repository.rows.emit(Cached.Content(titles(), refreshing = true))
        runCurrent()
        assertEquals(showing(RowContent.Loading), viewModel.state.value)
    }

    @Test
    fun aBackgroundRefreshThatFailsIsSilent() = runViewModelTest {
        openWith(Cached.Content(titles(first), refreshing = true))

        viewModel.test {
            assertEquals(showing(loaded(first)), awaitState())
            repository.rows.emit(Cached.Content(titles(first), refreshing = false, failure = AppError.Network()))
            runCurrent()
        }
    }

    @Test
    fun aRefreshShowsUntilTheRowIsNew() = runViewModelTest {
        openWith(Cached.Content(titles(first), refreshing = false))

        viewModel.test {
            awaitState()
            repository.rows.emit(Cached.Content(titles(first), refreshing = true))
            viewModel.onEvent(DiscoverEvent.Refresh)
            assertEquals(showing(loaded(first), refreshing = true), awaitState())

            repository.rows.emit(Cached.Content(titles(second), refreshing = false))

            assertEquals(showing(loaded(second), refreshing = true), awaitState())
            assertEquals(showing(loaded(second)), awaitState())
            assertEquals(listOf(false, true), repository.loads)
        }
    }

    @Test
    fun aRefreshThatFailsKeepsThePostersAndSaysWhy() = runViewModelTest {
        openWith(Cached.Content(titles(first), refreshing = false))

        viewModel.test {
            awaitState()
            repository.rows.emit(Cached.Content(titles(first), refreshing = true))
            viewModel.onEvent(DiscoverEvent.Refresh)
            assertEquals(showing(loaded(first), refreshing = true), awaitState())

            repository.rows.emit(Cached.Content(titles(first), refreshing = false, failure = AppError.NotAnswering()))

            assertEquals(showing(loaded(first)), awaitState())
            assertEquals(DiscoverSideEffect.RefreshFailed(LoadFailure.NotAnswering), awaitSideEffect())
        }
    }

    @Test
    fun aRefreshJoinsTheRequestThatIsRunning() = runViewModelTest {
        openWith(Cached.Content(titles(first), refreshing = true))

        viewModel.onEvent(DiscoverEvent.Refresh)
        runCurrent()

        assertEquals(showing(loaded(first), refreshing = true), viewModel.state.value)
        assertEquals(listOf(false), repository.loads)

        repository.rows.emit(Cached.Content(titles(second), refreshing = false))
        runCurrent()
        assertEquals(showing(loaded(second)), viewModel.state.value)
    }

    @Test
    fun aRefreshBeforeTheRowHasReadRoomStillFetches() = runViewModelTest {
        viewModel.onEvent(TrendingOnScreen)
        runCurrent()

        viewModel.onEvent(DiscoverEvent.Refresh)
        runCurrent()

        assertEquals(listOf(false, true), repository.loads)
    }

    @Test
    fun aRefreshThatFindsNothingStoredLeavesTheReasonToTheRow() = runViewModelTest {
        openWith(Cached.Failed(AppError.Network()))

        viewModel.test {
            awaitState()
            repository.rows.emit(Cached.Loading)
            viewModel.onEvent(DiscoverEvent.Refresh)
            runCurrent()
            repository.rows.emit(Cached.Failed(AppError.Network()))
            runCurrent()

            var state = awaitState()
            while (state != showing(RowContent.Failed(LoadFailure.Offline))) state = awaitState()
        }
    }

    /** The ViewModel with its row on screen, showing [row]. */
    private suspend fun TestScope.openWith(row: Cached<ChartTitles>) {
        repository.rows.emit(row)
        viewModel.onEvent(TrendingOnScreen)
        runCurrent()
    }

    private fun showing(content: RowContent, refreshing: Boolean = false) =
        DiscoverState(persistentListOf(ChartRow(Chart.TRENDING_ANIME, content)), refreshing)

    private fun loaded(media: MediaCard) = RowContent.Loaded(persistentListOf(media), TitleLanguage.ENGLISH)

    private fun titles(vararg media: MediaCard) = ChartTitles(media.toList(), TitleLanguage.ENGLISH)

    private companion object {
        val TrendingOnScreen = DiscoverEvent.RowsOnScreen(setOf(Chart.TRENDING_ANIME))
        val first = media(1)
        val second = media(2)
    }
}

/** A card with nothing filled in but its [id] and a title. */
internal fun media(id: Int) = MediaCard(
    id = id,
    type = MediaType.ANIME,
    format = null,
    status = null,
    isAdult = false,
    title = MediaTitle(romaji = "Title $id", english = null, native = null),
    cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
    episodes = null,
    chapters = null,
    volumes = null,
    startYear = null,
    weightedScore = null,
    genres = emptyList(),
    nextAiringEpisode = null,
)
