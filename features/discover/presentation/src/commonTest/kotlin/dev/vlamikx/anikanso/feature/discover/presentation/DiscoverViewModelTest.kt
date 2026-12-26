// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.domain.RowTitles
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class DiscoverViewModelTest {

    private val repository = FakeDiscoverRepository()

    private lateinit var viewModel: DiscoverViewModel

    @Test
    fun aRowLoadsOnceItIsOnScreen() = runDiscoverTest {
        viewModel.test {
            assertEquals(DiscoverState(), awaitState())
            assertEquals(showing(RowContent.Loading), awaitState())
            runCurrent()
            assertEquals(emptyList(), repository.loads)

            viewModel.onEvent(TrendingOnScreen)
            repository.trending.emit(Cached.Content(titles(first), refreshing = false))

            assertEquals(showing(loaded(first)), awaitState())
            assertEquals(listOf(false), repository.loads.map { it.second })
        }
    }

    @Test
    fun aRowThatComesBackOnScreenIsCheckedAgain() = runDiscoverTest {
        openWith(Cached.Content(titles(first), refreshing = false))

        viewModel.onEvent(TrendingOnScreen)
        runCurrent()
        assertEquals(listOf(false), repository.loads.map { it.second })

        viewModel.onEvent(DiscoverEvent.RowsOnScreen(emptySet()))
        viewModel.onEvent(TrendingOnScreen)
        runCurrent()
        assertEquals(listOf(false, false), repository.loads.map { it.second })
    }

    @Test
    fun aRowSaysWhyItFailedAndRetries() = runDiscoverTest {
        openWith(Cached.Failed(AppError.Network()))
        assertEquals(showing(RowContent.Failed(LoadFailure.Offline)), viewModel.state.value)

        viewModel.onEvent(DiscoverEvent.Retry(LandingRow.TRENDING_ANIME))
        repository.trending.emit(Cached.Loading)
        runCurrent()
        assertEquals(showing(RowContent.Loading), viewModel.state.value)
        // A second tap while it loads asks for nothing.
        viewModel.onEvent(DiscoverEvent.Retry(LandingRow.TRENDING_ANIME))
        runCurrent()

        assertEquals(listOf(false, true), repository.loads.map { it.second })
    }

    @Test
    fun aChartWithNothingInItFailed() = runDiscoverTest {
        openWith(Cached.Content(titles(), refreshing = false))

        assertEquals(showing(RowContent.Failed(LoadFailure.Other)), viewModel.state.value)

        viewModel.onEvent(DiscoverEvent.Retry(LandingRow.TRENDING_ANIME))
        repository.trending.emit(Cached.Content(titles(), refreshing = true))
        runCurrent()
        assertEquals(showing(RowContent.Loading), viewModel.state.value)
    }

    @Test
    fun aBackgroundRefreshThatFailsIsSilent() = runDiscoverTest {
        openWith(Cached.Content(titles(first), refreshing = true))

        viewModel.test {
            assertEquals(showing(loaded(first)), awaitState())
            repository.trending.emit(Cached.Content(titles(first), refreshing = false, failure = AppError.Network()))
            runCurrent()
        }
    }

    @Test
    fun aRefreshShowsUntilTheRowIsNew() = runDiscoverTest {
        openWith(Cached.Content(titles(first), refreshing = false))

        viewModel.test {
            awaitState()
            repository.trending.emit(Cached.Content(titles(first), refreshing = true))
            viewModel.onEvent(DiscoverEvent.Refresh)
            assertEquals(showing(loaded(first), refreshing = true), awaitState())

            repository.trending.emit(Cached.Content(titles(second), refreshing = false))

            assertEquals(showing(loaded(second), refreshing = true), awaitState())
            assertEquals(showing(loaded(second)), awaitState())
            assertEquals(listOf(false, true), repository.loads.map { it.second })
        }
    }

    @Test
    fun aRefreshThatFailsKeepsThePostersAndSaysWhy() = runDiscoverTest {
        openWith(Cached.Content(titles(first), refreshing = false))

        viewModel.test {
            awaitState()
            repository.trending.emit(Cached.Content(titles(first), refreshing = true))
            viewModel.onEvent(DiscoverEvent.Refresh)
            assertEquals(showing(loaded(first), refreshing = true), awaitState())

            repository.trending.emit(
                Cached.Content(titles(first), refreshing = false, failure = AppError.NotAnswering()),
            )

            assertEquals(showing(loaded(first)), awaitState())
            assertEquals(DiscoverSideEffect.RefreshFailed(LoadFailure.NotAnswering), awaitSideEffect())
        }
    }

    @Test
    fun aRefreshJoinsTheRequestThatIsRunning() = runDiscoverTest {
        openWith(Cached.Content(titles(first), refreshing = true))

        viewModel.onEvent(DiscoverEvent.Refresh)
        runCurrent()

        assertEquals(showing(loaded(first), refreshing = true), viewModel.state.value)
        assertEquals(listOf(false), repository.loads.map { it.second })

        repository.trending.emit(Cached.Content(titles(second), refreshing = false))
        runCurrent()
        assertEquals(showing(loaded(second)), viewModel.state.value)
    }

    @Test
    fun aRefreshBeforeTheRowHasReadRoomStillFetches() = runDiscoverTest {
        viewModel.onEvent(TrendingOnScreen)
        runCurrent()

        viewModel.onEvent(DiscoverEvent.Refresh)
        runCurrent()

        assertEquals(listOf(false, true), repository.loads.map { it.second })
    }

    @Test
    fun aRefreshThatFindsNothingStoredLeavesTheReasonToTheRow() = runDiscoverTest {
        openWith(Cached.Failed(AppError.Network()))

        viewModel.test {
            awaitState()
            repository.trending.emit(Cached.Loading)
            viewModel.onEvent(DiscoverEvent.Refresh)
            runCurrent()
            repository.trending.emit(Cached.Failed(AppError.Network()))
            runCurrent()

            var state = awaitState()
            while (state != showing(RowContent.Failed(LoadFailure.Offline))) state = awaitState()
        }
    }

    @Test
    fun theSwitchShowsTheRowsOfTheOtherTypeAndOnlyThoseLoad() = runDiscoverTest {
        openWith(Cached.Content(titles(first), refreshing = false))
        assertEquals(LandingRow.of(MediaType.ANIME), viewModel.state.value.rows.map { it.row })

        viewModel.onEvent(DiscoverEvent.TypePicked(MediaType.MANGA))
        runCurrent()

        assertEquals(MediaType.MANGA, viewModel.state.value.type)
        assertEquals(
            listOf(
                LandingRow.TRENDING_MANGA,
                LandingRow.POPULAR_MANGA,
                LandingRow.POPULAR_MANHWA,
                LandingRow.TOP_100_MANGA,
            ),
            viewModel.state.value.rows.map { it.row },
        )
        viewModel.onEvent(DiscoverEvent.RowsOnScreen(setOf(LandingRow.TRENDING_MANGA)))
        runCurrent()
        assertEquals(LandingRow.TRENDING_MANGA to false, repository.loads.last())
        assertEquals(2, repository.loads.size)
    }

    @Test
    fun theOtherTypesRowsAreThereAtOnceWhenTheSwitchGoesBack() = runDiscoverTest {
        openWith(Cached.Content(titles(first), refreshing = false))

        viewModel.onEvent(DiscoverEvent.TypePicked(MediaType.MANGA))
        runCurrent()
        viewModel.onEvent(DiscoverEvent.TypePicked(MediaType.ANIME))
        runCurrent()

        assertEquals(showing(loaded(first)), viewModel.state.value)
    }

    @Test
    fun aSwitchLetsGoOfTheRefreshThatWasRunning() = runDiscoverTest {
        openWith(Cached.Content(titles(first), refreshing = true))
        viewModel.onEvent(DiscoverEvent.Refresh)

        viewModel.test {
            assertEquals(true, awaitState().refreshing)
            viewModel.onEvent(DiscoverEvent.TypePicked(MediaType.MANGA))
            assertEquals(false, awaitState().refreshing)

            // It fails when nobody waits for it any more.
            repository.trending.emit(
                Cached.Content(titles(first), refreshing = false, failure = AppError.Network()),
            )
            runCurrent()
        }
    }

    @Test
    fun theOtherTypesRowsAreGoneOnceAdultContentIsOff() = runDiscoverTest {
        repository.showAdult.value = true
        openWith(Cached.Content(withAdult(first), refreshing = false))
        assertEquals(showing(loaded(first)), viewModel.state.value)

        viewModel.onEvent(DiscoverEvent.TypePicked(MediaType.MANGA))
        runCurrent()
        repository.showAdult.value = false
        runCurrent()

        viewModel.test {
            assertEquals(MediaType.MANGA, awaitState().type)
            viewModel.onEvent(DiscoverEvent.TypePicked(MediaType.ANIME))
            // Room hasn't answered: the row still gives what it did.
            assertEquals(showing(RowContent.Loading), awaitState())
            runCurrent()

            repository.trending.emit(Cached.Content(titles(second), refreshing = false))
            assertEquals(showing(loaded(second)), awaitState())
        }
    }

    @Test
    fun theShownRowsAreGoneOnceAdultContentIsOff() = runDiscoverTest {
        repository.showAdult.value = true
        openWith(Cached.Content(withAdult(first), refreshing = false))

        viewModel.test {
            assertEquals(showing(loaded(first)), awaitState())
            repository.showAdult.value = false
            assertEquals(showing(RowContent.Loading), awaitState())

            repository.trending.emit(Cached.Content(titles(second), refreshing = false))
            assertEquals(showing(loaded(second)), awaitState())
        }
    }

    /** The rows and the option are read apart, so either may be the first to say that adult content is off. */
    @Test
    fun rowsWithoutAdultMediaStayWhenAdultContentGoesOff() = runDiscoverTest {
        repository.showAdult.value = true
        openWith(Cached.Content(titles(first), refreshing = false))

        viewModel.test {
            assertEquals(showing(loaded(first)), awaitState())
            repository.showAdult.value = false
            runCurrent()
        }
    }

    /** A list that is followed fetches when it is emptied, as at a logout. */
    @Test
    fun theHiddenRowsStopFollowingTheirLists() = runDiscoverTest {
        openWith(Cached.Content(titles(first), refreshing = false))
        assertEquals(1, repository.trending.subscriptionCount.value)

        viewModel.onEvent(DiscoverEvent.TypePicked(MediaType.MANGA))
        runCurrent()
        assertEquals(0, repository.trending.subscriptionCount.value)

        // The screen never drew the manga, so the rows it reported are still the anime's.
        viewModel.onEvent(DiscoverEvent.TypePicked(MediaType.ANIME))
        runCurrent()
        assertEquals(1, repository.trending.subscriptionCount.value)
    }

    @Test
    fun aTypeThatCannotBeKeptIsNotShown() = runDiscoverTest {
        openWith(Cached.Content(titles(first), refreshing = false))
        repository.typeFailure = AppError.Unknown()

        viewModel.onEvent(DiscoverEvent.TypePicked(MediaType.MANGA))
        runCurrent()

        assertEquals(MediaType.ANIME, viewModel.state.value.type)
    }

    @Test
    fun aPosterOpensItsDetails() = runDiscoverTest {
        viewModel.onEvent(DiscoverEvent.MediaClicked(7))

        assertEquals(DiscoverSideEffect.OpenMedia(7), viewModel.sideEffects.first())
    }

    @Test
    fun seeAllOpensTheChart() = runDiscoverTest {
        viewModel.onEvent(DiscoverEvent.SeeAllClicked(LandingRow.POPULAR_MANHWA))

        assertEquals(DiscoverSideEffect.OpenChart(Chart.POPULAR_MANHWA), viewModel.sideEffects.first())
    }

    @Test
    fun seeAllOnARowOfASeasonOpensTheSeasonItShows() = runDiscoverTest(NewYearsEve) {
        val seasons = mapOf(
            LandingRow.POPULAR_THIS_SEASON to Season(MediaSeason.WINTER, 2027),
            LandingRow.UPCOMING_NEXT_SEASON to Season(MediaSeason.SPRING, 2027),
        )
        for ((row, season) in seasons) {
            viewModel.onEvent(DiscoverEvent.SeeAllClicked(row))

            assertEquals(DiscoverSideEffect.OpenSeason(season), viewModel.sideEffects.first())
        }
    }

    @Test
    fun theSearchOpensOnTheShownType() = runDiscoverTest {
        // Before the type has been read.
        viewModel.onEvent(DiscoverEvent.SearchClicked)
        assertEquals(DiscoverSideEffect.OpenSearch(SearchType.ANIME), viewModel.sideEffects.first())

        repository.shownType.value = MediaType.MANGA
        runCurrent()
        viewModel.onEvent(DiscoverEvent.SearchClicked)
        assertEquals(DiscoverSideEffect.OpenSearch(SearchType.MANGA), viewModel.sideEffects.first())
    }

    /** The ViewModel with its row on screen, showing [row]. */
    private fun runDiscoverTest(now: Instant = TestStart, test: suspend TestScope.() -> Unit) = runViewModelTest {
        viewModel = DiscoverViewModel(repository, testClock(now), TestTimeZoneProvider, libraryOf(repository))
        test()
    }

    private suspend fun TestScope.openWith(row: Cached<RowTitles>) {
        repository.trending.emit(row)
        viewModel.onEvent(TrendingOnScreen)
        runCurrent()
    }

    /** The anime's landing with [content] in its first row, and the others never scrolled to. */
    private fun showing(content: RowContent, refreshing: Boolean = false) = DiscoverState(
        type = MediaType.ANIME,
        rows = LandingRow.of(MediaType.ANIME)
            .map { if (it == LandingRow.TRENDING_ANIME) ShownRow(it, content) else ShownRow(it) }
            .toImmutableList(),
        refreshing = refreshing,
    )

    private fun loaded(media: MediaCard) = RowContent.Loaded(persistentListOf(media), TitleLanguage.ENGLISH)

    private fun titles(vararg media: MediaCard) = RowTitles(media.toList(), TitleLanguage.ENGLISH, withAdult = false)

    private fun withAdult(vararg media: MediaCard) = titles(*media).copy(withAdult = true)

    private companion object {
        /** In the test's time zone the next year has begun. */
        val NewYearsEve = Instant.parse("2026-12-31T18:00:00Z")
        val TrendingOnScreen = DiscoverEvent.RowsOnScreen(setOf(LandingRow.TRENDING_ANIME))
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
