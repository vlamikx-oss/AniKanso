// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class ChartViewModelTest {

    private val repository = FakeDiscoverRepository()
    private val settings = FakeDeviceSettings()
    private val viewModel by lazy {
        ChartViewModel(Chart.TOP_100_MANGA, repository, settings, TestScope().libraryOf(repository))
    }

    @Test
    fun itShowsItsChartInTheListLayoutAndTheTitleLanguage() = runViewModelTest {
        settings.listLayout.value = ListLayout.Compact

        viewModel.test {
            assertEquals(ChartState(Chart.TOP_100_MANGA), awaitState())
            assertEquals(ChartLook(ListLayout.Compact, TitleLanguage.ENGLISH), awaitState().look)

            settings.listLayout.value = ListLayout.Standard
            assertEquals(ChartLook(ListLayout.Standard, TitleLanguage.ENGLISH), awaitState().look)
        }
    }

    @Test
    fun itsTitlesAreTheRepositorysChart() = runViewModelTest {
        val titles = listOf(RankedTitle(1, media(7)), RankedTitle(2, media(7)))
        repository.chart.value = PagingData.from(titles)

        showPaged(viewModel.titles) {
            runUntilIdle()
            assertEquals(titles, items)
        }
        assertEquals(listOf(Chart.TOP_100_MANGA), repository.charts)
    }

    @Test
    fun aRefreshReloadsTheTitlesAndLastsUntilTheyAreNew() = runViewModelTest {
        viewModel.test {
            awaitState()
            awaitState()

            viewModel.onEvent(ChartEvent.Refresh)
            assertEquals(true, awaitState().refreshing)
            assertEquals(ChartSideEffect.ReloadTitles, awaitSideEffect())

            repository.chartRefreshed(null)
            assertEquals(false, awaitState().refreshing)
        }
    }

    @Test
    fun aRefreshThatFailsSaysWhy() = runViewModelTest {
        viewModel.test {
            awaitState()
            awaitState()
            viewModel.onEvent(ChartEvent.Refresh)
            awaitState()
            awaitSideEffect()

            repository.chartRefreshed(AppError.NotAnswering())

            assertEquals(false, awaitState().refreshing)
            assertEquals(ChartSideEffect.RefreshFailed(LoadFailure.NotAnswering), awaitSideEffect())
        }
    }

    /** An old Chart is fetched again when it is opened, which nobody asked for. */
    @Test
    fun aRefreshNobodyAskedForFailsInSilence() = runViewModelTest {
        viewModel.test {
            awaitState()
            awaitState()

            repository.chartRefreshed(AppError.Network())
            runCurrent()
        }
    }

    @Test
    fun aTitleOpensItsDetails() = runViewModelTest {
        viewModel.onEvent(ChartEvent.MediaClicked(7))

        assertEquals(ChartSideEffect.OpenMedia(7), viewModel.sideEffects.first())
    }

    @Test
    fun backGoesBack() = runViewModelTest {
        viewModel.onEvent(ChartEvent.BackClicked)

        assertEquals(ChartSideEffect.GoBack, viewModel.sideEffects.first())
    }
}
