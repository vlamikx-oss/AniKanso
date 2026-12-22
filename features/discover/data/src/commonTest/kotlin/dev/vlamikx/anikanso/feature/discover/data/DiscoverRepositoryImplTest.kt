// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.discover.data.ScriptedDiscoverRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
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

        assertEquals((1..15).toList(), assertIs<Cached.Content<List<MediaCard>>>(row).value.map { it.id })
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

        val row = assertIs<Cached.Content<List<MediaCard>>>(settledRow())
        assertEquals((51..65).toList(), row.value.map { it.id })
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aFailureKeepsWhatIsStored() = runRepositoryTest {
        val error = AppError.NotAnswering()
        remote.enqueueChart(Result.success(page(1..50)))
        remote.enqueueChart(Result.failure(error))
        settledRow()

        val row = assertIs<Cached.Content<List<MediaCard>>>(settledRow(refresh = true))

        assertEquals((1..15).toList(), row.value.map { it.id })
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

        val row = assertIs<Cached.Content<List<MediaCard>>>(settledRow())

        assertEquals((2..16).toList(), row.value.map { it.id })
    }

    private fun runRepositoryTest(test: suspend RepositoryTest.() -> Unit) = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        val clock = testClock()
        val remote = ScriptedDiscoverRemoteDataSource(clock)
        RepositoryTest(database, remote, DiscoverRepositoryImpl(remote, database, clock)).test()
        database.close()
    }

    private class RepositoryTest(
        val database: AppDatabase,
        val remote: ScriptedDiscoverRemoteDataSource,
        private val repository: DiscoverRepositoryImpl,
    ) {
        /** The Trending row once nothing is being fetched for it. */
        suspend fun settledRow(refresh: Boolean = false): Cached<List<MediaCard>> =
            repository.row(Chart.TRENDING_ANIME, refresh)
                .first { it is Cached.Failed || (it is Cached.Content && !it.refreshing) }
    }

    private fun trendingAt(at: Instant) =
        Call.ChartPage(Chart.TRENDING_ANIME, page = 1, showAdult = false, Lane.Now, at)

    private fun page(ids: IntRange) = CataloguePage(ids.map { CatalogueItem.Media(card(it)) }, hasNextPage = true)
}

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
