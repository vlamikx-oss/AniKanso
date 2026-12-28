// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.saveable.SaverScope
import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.paging.PagedContent
import dev.vlamikx.anikanso.core.ui.paging.toContent
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.discover.domain.SeasonFormats
import dev.vlamikx.anikanso.feature.discover.domain.SeasonSort
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class SeasonalViewModelTest {

    private val repository = FakeDiscoverRepository()
    private val settings = FakeDeviceSettings()
    private lateinit var viewModel: SeasonalViewModel

    private val shown: SeasonalChart get() = viewModel.state.value.chart

    @Test
    fun itOpensOnTheSeasonsRowInTheListLayoutAndTheTitleLanguage() = runSeasonalTest {
        settings.listLayout.value = ListLayout.Compact
        runCurrent()

        val look = ChartLook(ListLayout.Compact, TitleLanguage.ENGLISH)
        assertEquals(SeasonalState(SeasonalChart(Fall2026), newestYear = 2028, look), viewModel.state.value)
        assertEquals(listOf(SeasonalChart(Fall2026)), repository.seasons)
    }

    @Test
    fun theArrowsStepOneSeason() = runSeasonalTest {
        viewModel.onEvent(SeasonalEvent.NextClicked)
        assertEquals(Season(MediaSeason.WINTER, 2027), shown.season)

        repeat(2) { viewModel.onEvent(SeasonalEvent.PreviousClicked) }
        assertEquals(Season(MediaSeason.SUMMER, 2026), shown.season)
    }

    /** It is 2026 in UTC, and 2027 already in the test's time zone. */
    @Test
    fun theSeasonsAreThoseFrom1940ToNextYear() = runSeasonalTest {
        viewModel.onEvent(SeasonalEvent.SeasonPicked(Season(MediaSeason.SUMMER, 2028)))
        repeat(3) { viewModel.onEvent(SeasonalEvent.NextClicked) }
        assertEquals(Season(MediaSeason.FALL, 2028), shown.season)
        assertEquals(null, viewModel.state.value.next)

        viewModel.onEvent(SeasonalEvent.SeasonPicked(Season(MediaSeason.SPRING, 1940)))
        repeat(3) { viewModel.onEvent(SeasonalEvent.PreviousClicked) }
        assertEquals(Season(MediaSeason.WINTER, 1940), shown.season)
        assertEquals(null, viewModel.state.value.previous)
    }

    @Test
    fun aLinkToAnotherYearOpensOnTheNearest() {
        for ((year, nearest) in mapOf(1917 to 1940, 1940 to 1940, 2028 to 2028, 3000 to 2028)) {
            runSeasonalTest(SeasonalChart(Season(MediaSeason.SPRING, year))) {
                assertEquals(Season(MediaSeason.SPRING, nearest), shown.season)
            }
        }
    }

    @Test
    fun aSeasonKeepsTheFormatsAndTheSort() = runSeasonalTest {
        viewModel.onEvent(SeasonalEvent.FormatToggled(MediaFormat.MOVIE))
        viewModel.onEvent(SeasonalEvent.SortPicked(SeasonSort.TITLE))
        viewModel.onEvent(SeasonalEvent.SeasonPicked(Season(MediaSeason.SPRING, 1998)))

        val expected = SeasonalChart(
            Season(MediaSeason.SPRING, 1998),
            SeasonFormats.toSet() - MediaFormat.MOVIE,
            SeasonSort.TITLE,
        )
        assertEquals(expected, shown)
    }

    @Test
    fun theLastFormatStaysOn() = runSeasonalTest {
        assertEquals(SeasonFormats.toSet(), shown.formats)
        for (format in SeasonFormats) viewModel.onEvent(SeasonalEvent.FormatToggled(format))
        assertEquals(setOf(MediaFormat.SPECIAL), shown.formats)

        viewModel.onEvent(SeasonalEvent.FormatToggled(MediaFormat.TV))
        viewModel.onEvent(SeasonalEvent.FormatToggled(MediaFormat.SPECIAL))
        assertEquals(setOf(MediaFormat.TV), shown.formats)
    }

    @Test
    fun anotherSeasonEndsTheOneBeforeItAndTheSameOneIsNoChange() = runSeasonalTest {
        viewModel.onEvent(SeasonalEvent.NextClicked)
        runCurrent()
        viewModel.onEvent(SeasonalEvent.SeasonPicked(Season(MediaSeason.WINTER, 2027)))
        runCurrent()

        val winter = SeasonalChart(Season(MediaSeason.WINTER, 2027))
        assertEquals(listOf(SeasonalChart(Fall2026), winter), repository.seasons)
        assertEquals(listOf(winter), repository.openSeasons)
    }

    /** Else they would be there under the name of the next one, until AniList answers. */
    @Test
    fun theTitlesOfASeasonGoWithItsName() = runViewModelTest {
        val titles = listOf(RankedTitle(1, media(7)), RankedTitle(2, media(7)))
        repository.season.value = PagingData.from(titles)
        viewModel = viewModelOf(SeasonalChart(Fall2026))

        showPaged(viewModel.titles) {
            runUntilIdle()
            assertEquals(titles, items)

            repository.seasonsAnswer = false
            viewModel.onEvent(SeasonalEvent.NextClicked)
            runUntilIdle()

            assertEquals(emptyList(), items)
            assertEquals(PagedContent.Loading, loadStates.toContent(items.size))
        }
    }

    @Test
    fun aRefreshReloadsTheTitlesAndLastsUntilTheyAreNew() = runSeasonalTest {
        viewModel.onEvent(SeasonalEvent.Refresh)
        assertEquals(true, viewModel.state.value.refreshing)
        assertEquals(SeasonalSideEffect.ReloadTitles, viewModel.sideEffects.first())

        repository.seasonRefreshed(null)
        assertEquals(false, viewModel.state.value.refreshing)
    }

    @Test
    fun aRefreshThatFailsSaysWhy() = runSeasonalTest {
        viewModel.onEvent(SeasonalEvent.Refresh)
        assertEquals(SeasonalSideEffect.ReloadTitles, viewModel.sideEffects.first())

        repository.seasonRefreshed(AppError.NotAnswering())

        assertEquals(false, viewModel.state.value.refreshing)
        assertEquals(SeasonalSideEffect.RefreshFailed(LoadFailure.NotAnswering), viewModel.sideEffects.first())
    }

    /** The titles that someone waited for aren't there anymore, and an old Season is fetched again without being asked. */
    @Test
    fun anotherSeasonEndsTheRefreshAndFailsInSilence() = runSeasonalTest {
        viewModel.onEvent(SeasonalEvent.Refresh)
        assertEquals(SeasonalSideEffect.ReloadTitles, viewModel.sideEffects.first())

        viewModel.onEvent(SeasonalEvent.NextClicked)
        assertEquals(false, viewModel.state.value.refreshing)
        repository.seasonRefreshed(AppError.Network())
        viewModel.onEvent(SeasonalEvent.BackClicked)

        assertEquals(SeasonalSideEffect.GoBack, viewModel.sideEffects.first())
        viewModel.onEvent(SeasonalEvent.MediaClicked(7))
        assertEquals(SeasonalSideEffect.OpenMedia(7), viewModel.sideEffects.first())
    }

    /** Else its "Retry" would refresh another Season than the one it is about. */
    @Test
    fun whatIsSaidAboutAChartGoesWithIt() = runSeasonalTest {
        val said = viewModel.whileShown()
        viewModel.onEvent(SeasonalEvent.Refresh)
        runCurrent()
        assertEquals(true, said.isActive)

        viewModel.onEvent(SeasonalEvent.NextClicked)
        runCurrent()
        assertEquals(true, said.isCompleted)
    }

    @Test
    fun whatIsShownIsKeptWhileTheAppIsAway() {
        val charts = listOf(
            SeasonalChart(Fall2026),
            SeasonalChart(Season(MediaSeason.WINTER, 1940), setOf(MediaFormat.OVA), SeasonSort.START_DATE),
        )
        for (chart in charts) {
            val saved = with(SeasonalChartSaver) { SaverScope { true }.save(chart) }
            assertEquals(chart, SeasonalChartSaver.restore(checkNotNull(saved)))
        }
    }

    /** With the titles on screen: nobody asks AniList for ones that aren't. */
    private fun runSeasonalTest(start: SeasonalChart = SeasonalChart(Fall2026), test: suspend TestScope.() -> Unit) =
        runViewModelTest {
            viewModel = viewModelOf(start)
            viewModel.titles.launchIn(backgroundScope)
            runCurrent()
            test()
        }

    private fun TestScope.viewModelOf(start: SeasonalChart) = SeasonalViewModel(
        start,
        repository,
        settings,
        testClock(Instant.parse("2026-12-31T18:00:00Z")),
        TestTimeZoneProvider,
        libraryOf(repository),
    )

    private companion object {
        val Fall2026 = Season(MediaSeason.FALL, 2026)
    }
}
