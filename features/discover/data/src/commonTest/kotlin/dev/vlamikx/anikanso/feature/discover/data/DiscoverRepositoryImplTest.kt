// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import androidx.paging.LoadState
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.InMemorySettingsFile
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.discover.data.ScriptedDiscoverRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.domain.RowTitles
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** The Charts on real Room and the virtual clock. */
class DiscoverRepositoryImplTest {

    @Test
    fun aRowIsTheFirstFifteenOfOneRequestForAGuest() = runRepositoryTest {
        remote.enqueueChart(Result.success(page(1..50)))

        val row = settledRow()

        assertEquals((1..15).toList(), assertIs<Cached.Content<RowTitles>>(row).value.media.map { it.id })
        assertEquals(listOf<Call>(trendingAt(TestStart)), remote.calls)
        // The whole page is stored, where the Chart itself opens on it.
        assertNotNull(database.catalogueDao().media(50, showAdult = false).first())
        assertEquals(2, database.remoteKeyDao().remoteKey("chart:ANIME:TRENDING|adult=0")?.nextPage)
    }

    @Test
    fun aRowIsFetchedAgainAfterTwelveHours() = runRepositoryTest {
        repeat(2) { remote.enqueueChart(Result.success(page(1..50))) }
        settledRow()

        delay(12.hours - 1.minutes)
        settledRow()
        assertEquals(1, remote.calls.size)

        delay(1.minutes)
        settledRow()
        assertEquals(listOf<Call>(trendingAt(TestStart), trendingAt(TestStart + 12.hours)), remote.calls)
    }

    @Test
    fun aRefreshFetchesAFreshRow() = runRepositoryTest {
        remote.enqueueChart(Result.success(page(1..50)))
        remote.enqueueChart(Result.success(page(51..100)))
        settledRow()

        settledRow(refresh = true)

        val row = assertIs<Cached.Content<RowTitles>>(settledRow())
        assertEquals((51..65).toList(), row.value.media.map { it.id })
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aFailureKeepsWhatIsStored() = runRepositoryTest {
        val error = AppError.NotAnswering()
        remote.enqueueChart(Result.success(page(1..50)))
        remote.enqueueChart(Result.failure(error))
        settledRow()

        val row = assertIs<Cached.Content<RowTitles>>(settledRow(refresh = true))

        assertEquals((1..15).toList(), row.value.media.map { it.id })
        assertSame(error, row.failure)
    }

    @Test
    fun aFailureWithNothingStoredIsTheRowsOwn() = runRepositoryTest {
        val error = AppError.Network()
        remote.enqueueChart(Result.failure(error))

        assertEquals(Cached.Failed(error), settledRow())
    }

    @Test
    fun anAdultMediaNeverShows() = runRepositoryTest {
        // AniList was asked for none, but another screen may store one that this Chart has too.
        remote.enqueueChart(Result.success(page(1..50)))
        settledRow()
        database.catalogueDao().upsert(media = listOf(card(1).copy(isAdult = true)))

        val row = assertIs<Cached.Content<RowTitles>>(settledRow())

        assertEquals((2..16).toList(), row.value.media.map { it.id })
    }

    @Test
    fun aChangeOfTheTitleLanguageShowsAtOnceAndFetchesNothing() = runRepositoryTest {
        remote.enqueueChart(Result.success(page(1..50)))
        assertEquals(TitleLanguage.ROMAJI, assertIs<Cached.Content<RowTitles>>(settledRow()).value.titleLanguage)

        database.viewerWriteDao().replace(viewer.copy(titleLanguage = TitleLanguage.NATIVE))

        assertEquals(TitleLanguage.NATIVE, assertIs<Cached.Content<RowTitles>>(settledRow()).value.titleLanguage)
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun aViewerWhoShowsAdultContentHasAListOfTheirOwn() = runRepositoryTest {
        val adult = CataloguePage(listOf(CatalogueItem.Media(card(1).copy(isAdult = true))), hasNextPage = false)
        remote.enqueueChart(Result.success(adult))
        remote.enqueueChart(Result.success(page(1..50)))
        database.viewerWriteDao().replace(viewer.copy(displayAdultContent = true))

        val row = assertIs<Cached.Content<RowTitles>>(settledRow())

        assertEquals(listOf(true), row.value.media.map { it.isAdult })
        assertEquals(listOf<Call>(trendingAt(TestStart, showAdult = true)), remote.calls)

        // The Guest after the logout gets theirs, without the adult one.
        database.sessionDataDao().wipe()
        settledRow()
        assertEquals(trendingAt(TestStart, showAdult = false), remote.calls.last())
    }

    @Test
    fun everyRowOfAChartIsItsOwnList() = runRepositoryTest {
        val labels = mapOf(
            LandingRow.TRENDING_ANIME to "chart:ANIME:TRENDING|adult=0",
            LandingRow.POPULAR_ANIME to "chart:ANIME:POPULAR|adult=0",
            LandingRow.TOP_100_ANIME to "chart:ANIME:TOP_100|adult=0",
            LandingRow.TRENDING_MANGA to "chart:MANGA:TRENDING|adult=0",
            LandingRow.POPULAR_MANGA to "chart:MANGA:POPULAR|adult=0",
            LandingRow.POPULAR_MANHWA to "chart:MANGA:POPULAR_MANHWA|adult=0",
            LandingRow.TOP_100_MANGA to "chart:MANGA:TOP_100|adult=0",
        )
        assertEquals(LandingRow.entries.filter { it.chart != null }.toSet(), labels.keys)

        for ((row, label) in labels) {
            remote.enqueueChart(Result.success(page(1..50)))
            settledRow(row)
            assertEquals(row.chart, assertIs<Call.ChartPage>(remote.calls.last()).chart)
            assertNotNull(database.remoteKeyDao().remoteKey(label), "$row")
        }
    }

    /** The clock says 18:00 UTC on the last day of the year. In the test's time zone the next one has begun. */
    @Test
    fun theSeasonRowsFollowTheLocalDate() = runRepositoryTest(start = Instant.parse("2026-12-31T18:00:00Z")) {
        repeat(2) { remote.enqueueSeason(Result.success(page(1..50))) }

        settledRow(LandingRow.POPULAR_THIS_SEASON)
        settledRow(LandingRow.UPCOMING_NEXT_SEASON)

        assertEquals(
            listOf(Season(MediaSeason.WINTER, 2027), Season(MediaSeason.SPRING, 2027)),
            remote.calls.map { assertIs<Call.SeasonPage>(it).season },
        )
        // The seasonal chart opens on the same list, so its formats and sort are in the label.
        val rest = "|format=MOVIE,ONA,OVA,SPECIAL,TV,TV_SHORT|sort=POPULARITY|adult=0"
        assertNotNull(database.remoteKeyDao().remoteKey("season:2027:WINTER$rest"))
        assertNotNull(database.remoteKeyDao().remoteKey("season:2027:SPRING$rest"))
    }

    @Test
    fun aChartOpensOnThePageItsRowHasWithoutARequest() = runRepositoryTest {
        remote.enqueueChart(Result.success(page(1..50)))
        settledRow()

        scope.showPaged(repository.chart(Chart.TRENDING_ANIME)) {
            runUntilIdle()

            assertEquals((1..40).toList(), items.map { it.media.id })
            assertEquals((1..40).toList(), items.map { it.rank })
        }
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun aChartGoesOnToItsEnd() = runRepositoryTest {
        remote.enqueueChart(Result.success(page(1..50)))
        remote.enqueueChart(Result.success(page(51..100)))
        remote.enqueueChart(Result.success(page(101..110).copy(hasNextPage = false)))

        scope.showPaged(repository.chart(Chart.POPULAR_MANGA)) {
            repeat(8) {
                runUntilIdle()
                scrollToEnd()
            }
            runUntilIdle()

            assertEquals(110, items.last().rank)
            assertEquals(true, loadStates.append.endOfPaginationReached)
        }
        assertEquals(listOf(1, 2, 3), remote.calls.map { assertIs<Call.ChartPage>(it).page })
    }

    /** The states the Chart's screen tells it from: the refresh failed, and Room has no more. */
    @Test
    fun anOldChartThatCannotRefreshGoesOnAfterARetryAtItsEnd() = runRepositoryTest {
        remote.enqueueChart(Result.success(page(1..50)))
        settledRow()
        delay(13.hours)
        remote.enqueueChart(Result.failure(AppError.Network()))

        scope.showPaged(repository.chart(Chart.TRENDING_ANIME)) {
            repeat(4) {
                runUntilIdle()
                scrollToEnd()
            }
            runUntilIdle()
            assertEquals(50, items.last().rank)
            assertIs<LoadState.Error>(loadStates.mediator?.refresh)
            assertEquals(true, loadStates.source.append.endOfPaginationReached)
            assertEquals(false, loadStates.append.endOfPaginationReached)

            remote.enqueueChart(Result.success(page(1..50)))
            remote.enqueueChart(Result.success(page(51..60).copy(hasNextPage = false)))
            retry()
            repeat(4) {
                runUntilIdle()
                scrollToEnd()
            }
            runUntilIdle()
            assertEquals(60, items.last().rank)
        }
    }

    @Test
    fun theTop100StopsAtAHundred() = runRepositoryTest {
        for (chart in listOf(Chart.TOP_100_ANIME, Chart.TOP_100_MANGA)) {
            // AniList says that there is more after each of them.
            remote.enqueueChart(Result.success(page(1..50)))
            remote.enqueueChart(Result.success(page(51..100)))

            scope.showPaged(repository.chart(chart)) {
                repeat(8) {
                    runUntilIdle()
                    scrollToEnd()
                }
                runUntilIdle()

                // Paging lets go of the titles far above the ones on screen, so only the end is certain.
                assertEquals(100, items.last().rank)
                assertEquals(true, loadStates.append.endOfPaginationReached)
            }
        }
        assertEquals(4, remote.calls.size)
    }

    @Test
    fun aRefreshOfAChartSaysWhenItIsOverAndWhy() = runRepositoryTest {
        val error = AppError.NotAnswering()
        val ends = mutableListOf<Throwable?>()
        remote.enqueueChart(Result.success(page(1..50)))
        remote.enqueueChart(Result.failure(error))
        settledRow()

        scope.showPaged(repository.chart(Chart.TRENDING_ANIME, onRefreshed = { ends += it })) {
            runUntilIdle()
            assertEquals(emptyList(), ends)

            refresh()
            runUntilIdle()

            assertEquals(listOf<Throwable?>(error), ends)
            assertEquals((1..40).toList(), items.map { it.media.id })
        }
    }

    @Test
    fun theShownTypeIsAnimeUntilSomeonePicksMangaAndStaysAfterALogout() = runRepositoryTest {
        assertEquals(MediaType.ANIME, repository.shownType.first())

        assertEquals(Result.success(Unit), repository.setShownType(MediaType.MANGA))
        // A logout leaves the device's Settings alone.
        database.sessionDataDao().wipe()

        assertEquals(MediaType.MANGA, repository.shownType.first())
        assertEquals("manga", storedType())
    }

    private fun runRepositoryTest(start: Instant = TestStart, test: suspend RepositoryTest.() -> Unit) = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        val clock = testClock(start)
        val remote = ScriptedDiscoverRemoteDataSource(clock)
        InMemorySettingsFile().withStore { settings ->
            val repository = DiscoverRepositoryImpl(remote, database, settings, clock, TestTimeZoneProvider)
            RepositoryTest(this, database, remote, settings, repository).test()
        }
        database.close()
    }

    private class RepositoryTest(
        val scope: TestScope,
        val database: AppDatabase,
        val remote: ScriptedDiscoverRemoteDataSource,
        private val settings: SettingsStore,
        val repository: DiscoverRepositoryImpl,
    ) {
        /** The [row] once nothing is being fetched for it. */
        suspend fun settledRow(
            row: LandingRow = LandingRow.TRENDING_ANIME,
            refresh: Boolean = false,
        ): Cached<RowTitles> = repository.row(row, refresh)
            .first { it is Cached.Failed || (it is Cached.Content && !it.refreshing) }

        /** What the settings file has for the type: the name and the words are in every installed app. */
        suspend fun storedType(): String =
            settings.value(Setting("discover_type", default = "", encode = { it }, decode = { it })).first()
    }

    private fun trendingAt(at: Instant, showAdult: Boolean = false) =
        Call.ChartPage(Chart.TRENDING_ANIME, page = 1, showAdult, Lane.Now, at)

    private fun page(ids: IntRange) = CataloguePage(ids.map { CatalogueItem.Media(card(it)) }, hasNextPage = true)
}

private val viewer = ViewerEntity(
    id = 1,
    name = "Viewer",
    avatarMedium = null,
    avatarLarge = null,
    bannerImage = null,
    siteUrl = null,
    titleLanguage = TitleLanguage.ROMAJI,
    staffNameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
    displayAdultContent = false,
    scoreFormat = ScoreFormat.POINT_10,
    animeCustomLists = emptyList(),
    mangaCustomLists = emptyList(),
    advancedScoringEnabled = false,
    advancedScoringSections = emptyList(),
)

/** A card with nothing filled in but its [id] and a title. */
internal fun card(id: Int) = MediaCard(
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
