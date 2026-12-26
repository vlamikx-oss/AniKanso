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
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibraryEntryRows
import dev.vlamikx.anikanso.core.database.LibraryMediaEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.SearchType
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
import dev.vlamikx.anikanso.feature.discover.domain.Country
import dev.vlamikx.anikanso.feature.discover.domain.GenresAndTags
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.domain.LibraryFilter
import dev.vlamikx.anikanso.feature.discover.domain.LibraryStatuses
import dev.vlamikx.anikanso.feature.discover.domain.RowTitles
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SearchRequest
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.discover.domain.SearchSort
import dev.vlamikx.anikanso.feature.discover.domain.SeasonFormats
import dev.vlamikx.anikanso.feature.discover.domain.SeasonSort
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart
import dev.vlamikx.anikanso.feature.discover.domain.TagCategory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The Charts and the searches on real Room and the virtual clock. */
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
    fun theStatusesAreThoseOfTheLibraryByTheirMedia() = runRepositoryTest {
        assertEquals(LibraryStatuses(emptyMap(), isFetched = false), repository.libraryStatuses.first())

        database.libraryWriteDao().upsert(
            listOf(libraryRows(1, MediaListStatus.PLANNING), libraryRows(2, MediaListStatus.CURRENT)),
        )

        val statuses = mapOf(1 to MediaListStatus.PLANNING, 2 to MediaListStatus.CURRENT)
        assertEquals(LibraryStatuses(statuses, isFetched = false), repository.libraryStatuses.first())

        database.libraryWriteDao().setSync(LibrarySyncEntity(newestUpdatedAt = null, lastFullFetchAt = TestStart))
        assertEquals(LibraryStatuses(statuses, isFetched = true), repository.libraryStatuses.first())
    }

    @Test
    fun aViewerWhoShowsAdultContentHasAListOfTheirOwn() = runRepositoryTest {
        val adult = CataloguePage(listOf(CatalogueItem.Media(card(1).copy(isAdult = true))), hasNextPage = false)
        remote.enqueueChart(Result.success(adult))
        remote.enqueueChart(Result.success(page(1..50)))
        database.viewerWriteDao().replace(viewer.copy(displayAdultContent = true))

        val row = assertIs<Cached.Content<RowTitles>>(settledRow())

        assertEquals(listOf(true), row.value.media.map { it.isAdult })
        assertEquals(true, row.value.withAdult)
        assertEquals(listOf<Call>(trendingAt(TestStart, showAdult = true)), remote.calls)

        // The Guest after the logout gets theirs, without the adult one.
        database.sessionDataDao().wipe()
        assertEquals(false, assertIs<Cached.Content<RowTitles>>(settledRow()).value.withAdult)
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
            remote.calls.map { assertIs<Call.SeasonPage>(it).list.season },
        )
        val rest = "|format=MOVIE,ONA,OVA,SPECIAL,TV,TV_SHORT|sort=POPULARITY|adult=0"
        assertNotNull(database.remoteKeyDao().remoteKey("season:2027:WINTER$rest"))
        assertNotNull(database.remoteKeyDao().remoteKey("season:2027:SPRING$rest"))
    }

    @Test
    fun aSeasonAsItOpensIsTheListOfItsRow() = runRepositoryTest {
        val rows = mapOf(
            LandingRow.POPULAR_THIS_SEASON to thisSeason,
            LandingRow.UPCOMING_NEXT_SEASON to thisSeason.next(),
        )
        for ((row, season) in rows) {
            remote.enqueueSeason(Result.success(page(1..50)))
            settledRow(row)

            scope.showPaged(repository.season(SeasonalChart(season))) {
                runUntilIdle()
                assertEquals((1..40).toList(), items.map { it.media.id })
            }
        }
        assertEquals(rows.size, remote.calls.size)
    }

    @Test
    fun aSeasonGoesOnToItsEndFiftyAtATime() = runRepositoryTest {
        remote.enqueueSeason(Result.success(page(1..50)))
        remote.enqueueSeason(Result.success(page(51..70).copy(hasNextPage = false)))

        scope.showPaged(repository.season(SeasonalChart(thisSeason))) {
            repeat(4) {
                runUntilIdle()
                scrollToEnd()
            }
            runUntilIdle()

            assertEquals(70, items.last().media.id)
            assertEquals(true, loadStates.append.endOfPaginationReached)
        }
        val list = SeasonList(thisSeason, SeasonFormats, MediaOrder.POPULARITY)
        assertEquals(
            listOf<Call>(
                Call.SeasonPage(list, page = 1, false, Lane.Now, TestStart),
                Call.SeasonPage(list, page = 2, false, Lane.Now, TestStart),
            ),
            remote.calls,
        )
    }

    /** The labels name stored rows, so they never change. */
    @Test
    fun everySeasonFormatAndSortIsAnotherList() = runRepositoryTest {
        val all = "format=MOVIE,ONA,OVA,SPECIAL,TV,TV_SHORT"
        val chart = SeasonalChart(Season(MediaSeason.SPRING, 1998))
        val labels = mapOf(
            chart to "season:1998:SPRING|$all|sort=POPULARITY",
            chart.copy(season = Season(MediaSeason.SPRING, 1999)) to "season:1999:SPRING|$all|sort=POPULARITY",
            chart.copy(season = Season(MediaSeason.FALL, 1998)) to "season:1998:FALL|$all|sort=POPULARITY",
            // In whichever order they were turned on.
            chart.copy(formats = setOf(MediaFormat.OVA, MediaFormat.TV)) to
                "season:1998:SPRING|format=OVA,TV|sort=POPULARITY",
            chart.copy(sort = SeasonSort.SCORE) to "season:1998:SPRING|$all|sort=SCORE",
            chart.copy(sort = SeasonSort.START_DATE) to "season:1998:SPRING|$all|sort=START_DATE",
            chart.copy(sort = SeasonSort.TITLE) to "season:1998:SPRING|$all|sort=TITLE_ROMAJI",
        )
        for ((picked, label) in labels) {
            remote.enqueueSeason(Result.success(page(1..5).copy(hasNextPage = false)))

            scope.showPaged(repository.season(picked)) {
                runUntilIdle()
                assertEquals(5, items.size)
            }

            val list = assertIs<Call.SeasonPage>(remote.calls.last()).list
            assertEquals(picked.formats, list.formats.toSet(), label)
            assertNotNull(database.remoteKeyDao().remoteKey("$label|adult=0"), label)
        }
        assertEquals(labels.size, remote.calls.size)
        val onlyTwo = assertIs<Call.SeasonPage>(remote.calls[3]).list
        assertEquals(listOf(MediaFormat.TV, MediaFormat.OVA), onlyTwo.formats)
    }

    @Test
    fun aSeasonIsFreshForTwelveHours() = runRepositoryTest {
        repeat(2) { remote.enqueueSeason(Result.success(page(1..10).copy(hasNextPage = false))) }
        suspend fun open() = scope.showPaged(repository.season(SeasonalChart(thisSeason, sort = SeasonSort.SCORE))) {
            runUntilIdle()
            assertEquals(10, items.size)
        }
        open()

        delay(12.hours - 1.minutes)
        open()
        assertEquals(1, remote.calls.size)

        delay(1.minutes)
        open()
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aSeasonFromAToZFollowsTheTitleLanguage() = runRepositoryTest {
        for (language in TitleLanguage.entries) {
            database.sessionDataDao().wipe()
            database.viewerWriteDao().replace(viewer.copy(titleLanguage = language))
            remote.enqueueSeason(Result.success(page(1..5).copy(hasNextPage = false)))

            scope.showPaged(repository.season(SeasonalChart(thisSeason, sort = SeasonSort.TITLE))) { runUntilIdle() }

            val list = assertIs<Call.SeasonPage>(remote.calls.last()).list
            assertEquals("TITLE_$language".removeSuffix("_STYLISED"), list.order.name)
        }
    }

    /** The states the screen tells "No anime for" from. */
    @Test
    fun aSeasonWithoutAnimeIsAListThatEnded() = runRepositoryTest {
        remote.enqueueSeason(Result.success(CataloguePage(emptyList(), hasNextPage = false)))

        scope.showPaged(repository.season(SeasonalChart(Season(MediaSeason.WINTER, 1940)))) {
            runUntilIdle()

            assertEquals(emptyList(), items)
            assertIs<LoadState.NotLoading>(loadStates.refresh)
            assertEquals(true, loadStates.append.endOfPaginationReached)
        }
    }

    @Test
    fun aViewerWhoShowsAdultContentHasSeasonsOfTheirOwn() = runRepositoryTest {
        val adult = CataloguePage(listOf(CatalogueItem.Media(card(1).copy(isAdult = true))), hasNextPage = false)
        remote.enqueueSeason(Result.success(adult))
        database.viewerWriteDao().replace(viewer.copy(displayAdultContent = true))

        scope.showPaged(repository.season(SeasonalChart(thisSeason))) {
            runUntilIdle()
            assertEquals(1, items.size)
        }

        assertEquals(true, assertIs<Call.SeasonPage>(remote.calls.single()).showAdult)
    }

    @Test
    fun aSeasonWithAdultMediaIsGoneBeforeTheOneWithoutThemIsRead() = runRepositoryTest {
        repeat(2) { remote.enqueueSeason(Result.success(page(1..50))) }
        database.viewerWriteDao().replace(viewer.copy(displayAdultContent = true))

        scope.showPaged(repository.season(SeasonalChart(thisSeason))) {
            runUntilIdle()
            val sizes = mutableListOf(items.size)

            database.viewerWriteDao().replace(viewer.copy(displayAdultContent = false))
            // One step of the scheduler at a time, to see all that shows on the way.
            repeat(STEPS_TO_SETTLE) {
                if (items.size != sizes.last()) sizes += items.size
                yield()
            }

            assertEquals(listOf(40, 0, 40), sizes)
        }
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
    fun aSearchPagesOnInAListOfItsOwn() = runRepositoryTest {
        remote.enqueueSearch(Result.success(page(1..50)))
        remote.enqueueSearch(Result.success(page(51..60).copy(hasNextPage = false)))

        scope.showPaged(repository.search(SearchRequest(SearchType.MANGA, "Cowboy  Bebop"))) {
            repeat(4) {
                runUntilIdle()
                scrollToEnd()
            }
            runUntilIdle()

            assertEquals(SearchResult.Media(position = 59, card(60)), items.last())
            assertEquals(true, loadStates.append.endOfPaginationReached)
        }
        val search = MediaSearch(MediaType.MANGA, "Cowboy  Bebop", SearchFilters(), MediaOrder.RELEVANCE)
        assertEquals(
            listOf<Call>(
                Call.MediaSearchPage(search, page = 1, false, Lane.Now, TestStart),
                Call.MediaSearchPage(search, page = 2, false, Lane.Now, TestStart),
            ),
            remote.calls,
        )
        assertNotNull(database.remoteKeyDao().remoteKey("search:MANGA|query=cowboy bebop|sort=RELEVANCE|adult=0"))
    }

    /** The labels name stored rows, so they never change. */
    @Test
    fun everyFilterAndTheSortNameAnotherList() = runRepositoryTest {
        val labels = mapOf(
            SearchFilters(formats = setOf(MediaFormat.TV, MediaFormat.MOVIE)) to "format=MOVIE,TV|sort=POPULARITY",
            SearchFilters(statuses = setOf(MediaStatus.RELEASING)) to "sort=POPULARITY|status=RELEASING",
            SearchFilters(fromYear = 2010) to "from=2010|sort=POPULARITY",
            SearchFilters(toYear = 2019) to "sort=POPULARITY|to=2019",
            SearchFilters(genres = setOf("Slice of Life", "Drama")) to "genre=Drama,Slice of Life|sort=POPULARITY",
            SearchFilters(tags = setOf("Food")) to "sort=POPULARITY|tag=Food",
            SearchFilters(excludedGenres = setOf("Drama")) to "genre_not=Drama|sort=POPULARITY",
            SearchFilters(excludedTags = setOf("Food")) to "sort=POPULARITY|tag_not=Food",
            SearchFilters(country = Country.TAIWAN) to "country=TW|sort=POPULARITY",
            SearchFilters(library = LibraryFilter.ONLY) to "library=ONLY|sort=POPULARITY",
            SearchFilters(library = LibraryFilter.HIDE) to "library=HIDE|sort=POPULARITY",
            SearchFilters(
                formats = setOf(MediaFormat.TV),
                statuses = setOf(MediaStatus.FINISHED),
                fromYear = 2010,
                toYear = 2019,
                genres = setOf("Drama"),
                tags = setOf("Food"),
                country = Country.JAPAN,
            ) to "country=JP|format=TV|from=2010|genre=Drama|sort=POPULARITY|status=FINISHED|tag=Food|to=2019",
        )
        for ((filters, label) in labels) {
            remote.enqueueSearch(Result.success(page(1..5).copy(hasNextPage = false)))

            scope.showPaged(repository.search(SearchRequest(SearchType.ANIME, "", filters, SearchSort.POPULARITY))) {
                runUntilIdle()
                assertEquals(5, items.size)
            }

            assertEquals(filters, assertIs<Call.MediaSearchPage>(remote.calls.last()).search.filters)
            assertNotNull(database.remoteKeyDao().remoteKey("search:ANIME|$label|adult=0"), label)
        }
        assertEquals(labels.size, remote.calls.size)
    }

    @Test
    fun titlesAreSortedInTheLanguageTheyAreShownIn() = runRepositoryTest {
        suspend fun orderOf(sort: SearchSort): MediaOrder {
            remote.enqueueSearch(Result.success(page(1..5).copy(hasNextPage = false)))
            scope.showPaged(repository.search(SearchRequest(SearchType.ANIME, "title", sort = sort))) { runUntilIdle() }
            return assertIs<Call.MediaSearchPage>(remote.calls.last()).search.order
        }
        assertEquals(MediaOrder.TITLE_ROMAJI, orderOf(SearchSort.TITLE), "a Guest")

        for (language in TitleLanguage.entries) {
            database.sessionDataDao().wipe()
            database.viewerWriteDao().replace(viewer.copy(titleLanguage = language))
            assertEquals("TITLE_$language".removeSuffix("_STYLISED"), orderOf(SearchSort.TITLE).name)
        }
        for (sort in SearchSort.entries - SearchSort.TITLE) assertEquals(sort.name, orderOf(sort).name)
    }

    @Test
    fun aSearchIsFreshForAnHour() = runRepositoryTest {
        repeat(2) { remote.enqueueSearch(Result.success(page(1..10).copy(hasNextPage = false))) }
        suspend fun open() = scope.showPaged(repository.search(SearchRequest(SearchType.ANIME, "title"))) {
            runUntilIdle()
            assertEquals(10, items.size)
        }
        open()

        delay(1.hours - 1.minutes)
        open()
        assertEquals(1, remote.calls.size)

        delay(1.minutes)
        open()
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun everyKindOfPersonIsSearchedByItself() = runRepositoryTest {
        val kinds = mapOf(
            SearchType.CHARACTERS to PersonKind.CHARACTER,
            SearchType.STAFF to PersonKind.STAFF,
            SearchType.STUDIOS to PersonKind.STUDIO,
        )
        for ((type, kind) in kinds) {
            // The same id in every kind, as AniList has it.
            val person = PersonCard(kind, id = 1, name = PersonName(full = "$kind"))
            remote.enqueueSearch(Result.success(CataloguePage(listOf(CatalogueItem.Person(person)), false)))

            scope.showPaged(repository.search(SearchRequest(type, "kana"))) {
                runUntilIdle()
                assertEquals(listOf<SearchResult>(SearchResult.Person(position = 0, person)), items)
            }

            assertEquals(Call.PeopleSearchPage(kind, "kana", page = 1, Lane.Now, TestStart), remote.calls.last())
            assertNotNull(database.remoteKeyDao().remoteKey("search:$type|query=kana|adult=0"))
        }
    }

    /** The states the screen tells "No results" from, at first and from the device. */
    @Test
    fun aSearchThatFindsNothingIsAListThatEnded() = runRepositoryTest {
        remote.enqueueSearch(Result.success(CataloguePage(emptyList(), hasNextPage = false)))

        repeat(2) {
            scope.showPaged(repository.search(SearchRequest(SearchType.STAFF, "nobody"))) {
                runUntilIdle()

                assertEquals(emptyList(), items)
                assertIs<LoadState.NotLoading>(loadStates.refresh)
                assertEquals(true, loadStates.append.endOfPaginationReached)
            }
        }
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun aSearchThatIsLeftStopsItsRequest() = runRepositoryTest {
        val ends = mutableListOf<Throwable?>()
        remote.enqueueSearch(Result.success(page(1..50)))
        remote.answerAfter = 1.minutes

        scope.showPaged(repository.search(SearchRequest(SearchType.ANIME, "cow"), onRefreshed = { ends += it })) {
            delay(30.seconds)
            assertEquals(1, remote.calls.size)
        }
        delay(1.minutes)

        // Cancelled: over, but not failed, and it stored nothing.
        assertEquals(listOf<Throwable?>(null), ends)
        assertNull(database.remoteKeyDao().remoteKey("search:ANIME|query=cow|sort=RELEVANCE|adult=0"))
    }

    @Test
    fun aViewerWhoShowsAdultContentSearchesForItToo() = runRepositoryTest {
        val adult = CataloguePage(listOf(CatalogueItem.Media(card(1).copy(isAdult = true))), hasNextPage = false)
        remote.enqueueSearch(Result.success(adult))
        database.viewerWriteDao().replace(viewer.copy(displayAdultContent = true))

        scope.showPaged(repository.search(SearchRequest(SearchType.ANIME, "title"))) {
            runUntilIdle()
            assertEquals(1, items.size)
        }

        assertEquals(true, assertIs<Call.MediaSearchPage>(remote.calls.single()).showAdult)
        assertNotNull(database.remoteKeyDao().remoteKey("search:ANIME|query=title|sort=RELEVANCE|adult=1"))
    }

    /** A list on screen keeps its items until it is told of others, and Room takes a moment to read those. */
    @Test
    fun aChartWithAdultMediaIsGoneBeforeTheOneWithoutThemIsRead() = runRepositoryTest {
        repeat(2) { remote.enqueueChart(Result.success(page(1..50))) }
        database.viewerWriteDao().replace(viewer.copy(displayAdultContent = true))

        scope.showPaged(repository.chart(Chart.TRENDING_ANIME)) {
            runUntilIdle()
            val sizes = mutableListOf(items.size)

            database.viewerWriteDao().replace(viewer.copy(displayAdultContent = false))
            // One step of the scheduler at a time, to see all that shows on the way.
            repeat(STEPS_TO_SETTLE) {
                if (items.size != sizes.last()) sizes += items.size
                yield()
            }

            assertEquals(listOf(40, 0, 40), sizes)
        }
    }

    @Test
    fun theGenresAndTagsAreFetchedOnceAndKeptForAWeek() = runRepositoryTest {
        enqueueGenresAndTags()
        remote.enqueueGenres(Result.success(listOf("Drama")))
        remote.enqueueTags(Result.success(listOf(StoredTag("Food", "Theme-Arts", isAdult = false))))
        val expected = GenresAndTags(
            genres = listOf("Comedy", "Drama"),
            tags = listOf(
                TagCategory("Setting-Universe", listOf("Space")),
                TagCategory("Theme-Arts", listOf("Drawing", "Food")),
            ),
        )

        assertEquals(Cached.Content(expected, refreshing = false), settledGenresAndTags())
        delay(7.days - 1.minutes)
        assertEquals(Cached.Content(expected, refreshing = false), settledGenresAndTags())
        val first = listOf<Call>(Call.Genres(Lane.Now, TestStart), Call.Tags(Lane.Now, TestStart))
        assertEquals(first, remote.calls)

        delay(1.minutes)
        val newer = GenresAndTags(listOf("Drama"), listOf(TagCategory("Theme-Arts", listOf("Food"))))
        assertEquals(Cached.Content(newer, refreshing = false), settledGenresAndTags())
        val later = TestStart + 7.days
        assertEquals(first + listOf(Call.Genres(Lane.Now, later), Call.Tags(Lane.Now, later)), remote.calls)
        assertNotNull(database.snapshotDao().snapshot("genres-tags").first())
    }

    @Test
    fun aFailureKeepsTheStoredGenresAndTags() = runRepositoryTest {
        val error = AppError.NotAnswering()
        enqueueGenresAndTags()
        val stored = assertIs<Cached.Content<GenresAndTags>>(settledGenresAndTags()).value
        delay(8.days)
        // The genres alone aren't stored: the two are one snapshot.
        remote.enqueueGenres(Result.success(listOf("Horror")))
        remote.enqueueTags(Result.failure(error))

        assertEquals(Cached.Content(stored, refreshing = false, error), settledGenresAndTags())
    }

    @Test
    fun genresThatCannotBeFetchedAskForNoTags() = runRepositoryTest {
        val error = AppError.Network()
        remote.enqueueGenres(Result.failure(error))

        assertEquals(Cached.Failed(error), settledGenresAndTags())
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun adultGenresAndTagsAreOnlyForAViewerWithAdultContentOn() = runRepositoryTest {
        enqueueGenresAndTags()
        suspend fun shown() = assertIs<Cached.Content<GenresAndTags>>(settledGenresAndTags()).value.let { found ->
            found.genres + found.tags.flatMap { it.tags }
        }
        val forAll = listOf("Comedy", "Drama", "Space", "Drawing", "Food")

        assertEquals(forAll, shown())
        database.viewerWriteDao().replace(viewer)
        assertEquals(forAll, shown())
        database.viewerWriteDao().replace(viewer.copy(displayAdultContent = true))
        assertEquals(listOf("Comedy", "Drama", "Hentai", "Omegaverse", "Space", "Drawing", "Food"), shown())
        // From what is stored.
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun namesFollowTheViewersNameLanguage() = runRepositoryTest {
        assertEquals(StaffNameLanguage.ROMAJI_WESTERN, repository.staffNameLanguage.first())

        database.viewerWriteDao().replace(viewer.copy(staffNameLanguage = StaffNameLanguage.NATIVE))

        assertEquals(StaffNameLanguage.NATIVE, repository.staffNameLanguage.first())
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
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val database = inMemoryAppDatabase(dispatchers)
        val clock = testClock(start)
        val remote = ScriptedDiscoverRemoteDataSource(clock)
        InMemorySettingsFile().withStore { settings ->
            val repository =
                DiscoverRepositoryImpl(remote, database, settings, clock, TestTimeZoneProvider, dispatchers)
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

        /** Out of order, as AniList may give them, with an adult one of each. */
        fun enqueueGenresAndTags() {
            remote.enqueueGenres(Result.success(listOf("Drama", "Comedy", "Hentai")))
            remote.enqueueTags(
                Result.success(
                    listOf(
                        StoredTag("Food", "Theme-Arts", isAdult = false),
                        StoredTag("Space", "Setting-Universe", isAdult = false),
                        StoredTag("Drawing", "Theme-Arts", isAdult = false),
                        StoredTag("Omegaverse", "Setting-Universe", isAdult = true),
                    ),
                ),
            )
        }

        suspend fun settledGenresAndTags(): Cached<GenresAndTags> = repository.genresAndTags()
            .first { it is Cached.Failed || (it is Cached.Content && !it.refreshing) }

        /** What the settings file has for the type: the name and the words are in every installed app. */
        suspend fun storedType(): String =
            settings.value(Setting("discover_type", default = "", encode = { it }, decode = { it })).first()
    }

    private fun trendingAt(at: Instant, showAdult: Boolean = false) =
        Call.ChartPage(Chart.TRENDING_ANIME, page = 1, showAdult, Lane.Now, at)

    private fun page(ids: IntRange) = CataloguePage(ids.map { CatalogueItem.Media(card(it)) }, hasNextPage = true)
}

/** The one that [TestStart] is in. */
private val thisSeason = Season(MediaSeason.WINTER, 2026)

/** More steps than a list takes to be replaced on the test's dispatcher. */
private const val STEPS_TO_SETTLE = 1_000

/** What the Library has about an entry with no more than a [status]. */
private fun libraryRows(mediaId: Int, status: MediaListStatus) = LibraryEntryRows(
    entry = LibraryEntryEntity(
        mediaId = mediaId,
        entryId = null,
        status = status,
        scoreRaw = 0,
        progress = 0,
        progressVolumes = 0,
        rewatches = 0,
        priority = 0,
        private = false,
        notes = null,
        hiddenFromStatusLists = false,
        advancedScores = emptyMap(),
        startedYear = null,
        startedMonth = null,
        startedDay = null,
        completedYear = null,
        completedMonth = null,
        completedDay = null,
        createdAt = null,
        updatedAt = null,
    ),
    media = LibraryMediaEntity(mediaId, synonyms = emptyList(), searchText = ""),
    genres = emptySet(),
    customLists = emptySet(),
)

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
