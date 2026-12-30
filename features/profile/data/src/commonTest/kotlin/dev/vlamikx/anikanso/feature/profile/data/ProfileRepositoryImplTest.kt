// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.VIEWER_STATS_KEY
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.profile.data.ScriptedProfileRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.profile.data.ScriptedProfileRemoteDataSource.Companion.RefusedToken
import dev.vlamikx.anikanso.feature.profile.domain.ProfileViewer
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.StatsTag
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/** The Viewer and their Stats, on real Room and the virtual clock. */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class ProfileRepositoryImplTest {

    private val old = stats(animeTitles = 1)
    private val new = stats(animeTitles = 2)

    @Test
    fun theViewerFollowsTheirRow() = runProfileTest {
        repository.viewer().test {
            assertNull(awaitItem())

            database.viewerWriteDao().replace(testViewer)

            assertEquals(
                ProfileViewer("Viewer", "m", "l", "b", "https://anilist.co/user/7", ScoreFormat.POINT_100),
                awaitItem(),
            )
        }
    }

    @Test
    fun theFirstStatsAreFetchedInTheNowLaneAndStored() = runProfileTest {
        logIn()
        val answer = remote.enqueueLateStats()

        repository.stats().test {
            assertEquals(Cached.Loading, awaitItem())

            answer.complete(Result.success(ViewerStats(testViewer.id, new)))

            awaitUntil(Cached.Content(new, refreshing = false))
        }

        assertEquals(listOf<Call>(Call.Stats(Lane.Now, TestStart)), remote.calls)
        assertEquals(new, repository.storedStats().first())
        assertEquals(TestStart, database.snapshotDao().snapshot(VIEWER_STATS_KEY).first()?.fetchedAt)
    }

    @Test
    fun statsYoungerThanADayAreNotFetchedAgain() = runProfileTest {
        logIn()
        store(old)
        scope.advanceTimeBy(24.hours - 1.milliseconds)

        repository.stats().test {
            assertEquals(Cached.Content(old, refreshing = false), awaitItem())
            scope.advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(emptyList(), remote.calls)
    }

    @Test
    fun statsOfADayAgoShowWhileTheyAreFetchedAgain() = runProfileTest {
        logIn()
        store(old)
        scope.advanceTimeBy(24.hours)
        val answer = remote.enqueueLateStats()

        repository.stats().test {
            assertEquals(Cached.Content(old, refreshing = true), awaitItem())

            answer.complete(Result.success(ViewerStats(testViewer.id, new)))

            awaitUntil(Cached.Content(new, refreshing = false))
        }
        assertEquals(listOf<Call>(Call.Stats(Lane.Now, TestStart + 24.hours)), remote.calls)
    }

    @Test
    fun aStatusWithOneTitleComesFromTheLibrary() = runProfileTest {
        logIn()
        val short = stats(animeTitles = 3)
        store(short)
        val dropped = StatsGroup(MediaListStatus.DROPPED, titles = 1, meanScore = 40.0, amount = 0)
        val complete = short.copy(anime = short.anime.copy(statuses = short.anime.statuses + dropped))

        repository.stats().test {
            assertEquals(Cached.Content(short, refreshing = false), awaitItem())

            addToLibrary(mediaId = 5, MediaListStatus.DROPPED, scoreRaw = 40)

            assertEquals(Cached.Content(complete, refreshing = false), awaitItem())
        }
        assertEquals(complete, repository.storedStats().first())
    }

    @Test
    fun adultTagsAreThereOnlyWhileTheViewerHasAdultContentOn() = runProfileTest {
        logIn()
        val clean = stats(animeTitles = 3)
        val adultTag = group(StatsTag(9, "Adult", isAdult = true))
        val all = Stats(
            clean.scoreFormat,
            anime = clean.anime.copy(tags = clean.anime.tags + adultTag),
            manga = clean.manga.copy(tags = listOf(adultTag)),
        )
        store(all)

        repository.stats().test {
            assertEquals(Cached.Content(clean, refreshing = false), awaitItem())
            assertEquals(clean, repository.storedStats().first())

            database.viewerWriteDao().setDisplayAdultContent(testViewer.id, shown = true)

            assertEquals(Cached.Content(all, refreshing = false), awaitItem())
            assertEquals(all, repository.storedStats().first())
        }
        assertEquals(emptyList(), remote.calls)
    }

    @Test
    fun statsCountedInAnotherScoreFormatAreFetchedAgain() = runProfileTest {
        logIn()
        store(old)
        val inTens = stats(animeTitles = 1, scoreFormat = ScoreFormat.POINT_10)
        val answer = remote.enqueueLateStats()

        repository.stats().test {
            assertEquals(Cached.Content(old, refreshing = false), awaitItem())

            database.viewerWriteDao().replace(testViewer.copy(scoreFormat = ScoreFormat.POINT_10))
            assertEquals(Cached.Content(old, refreshing = true), awaitItem())
            answer.complete(Result.success(ViewerStats(testViewer.id, inTens)))

            awaitUntil(Cached.Content(inTens, refreshing = false))
        }
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun aRefreshFetchesFreshStatsAgainInTheNowLane() = runProfileTest {
        logIn()
        store(old)
        remote.enqueueStats(Result.success(ViewerStats(testViewer.id, new)))

        repository.stats(refresh = true).test {
            awaitUntil(Cached.Content(new, refreshing = false))
        }
        assertEquals(listOf<Call>(Call.Stats(Lane.Now, TestStart)), remote.calls)
    }

    @Test
    fun aFailureKeepsTheStoredStats() = runProfileTest {
        logIn()
        store(old)
        val error = AppError.Network()
        remote.enqueueStats(Result.failure(error))

        repository.stats(refresh = true).test {
            awaitUntil(Cached.Content(old, refreshing = false, failure = error))
        }
        assertEquals(old, repository.storedStats().first())
    }

    @Test
    fun aFailureWithNothingStoredIsGivenOnAsItIs() = runProfileTest {
        logIn()
        val answer = remote.enqueueLateStats()

        repository.stats().test {
            assertEquals(Cached.Loading, awaitItem())

            answer.complete(Result.failure(RefusedToken))

            assertEquals(Cached.Failed(RefusedToken), awaitItem())
        }
    }

    @Test
    fun nothingIsAskedForUntilThereIsAViewer() = runProfileTest {
        repository.stats().test {
            assertEquals(Cached.Loading, awaitItem())
            scope.advanceUntilIdle()
            assertEquals(emptyList(), remote.calls)

            remote.enqueueStats(Result.success(ViewerStats(testViewer.id, new)))
            logIn()

            awaitUntil(Cached.Content(new, refreshing = false))
        }
    }

    @Test
    fun aLogoutDropsTheAnswerThatIsOnItsWay() = runProfileTest {
        logIn()
        val answer = remote.enqueueLateStats()

        repository.stats().test {
            assertEquals(Cached.Loading, awaitItem())
            scope.advanceUntilIdle()
            assertEquals(1, remote.calls.size)

            database.sessionDataDao().wipe()
            scope.advanceUntilIdle()
            answer.complete(Result.success(ViewerStats(testViewer.id, new)))
            scope.advanceUntilIdle()

            expectNoEvents()
        }
        assertNull(repository.storedStats().first())
    }

    @Test
    fun statsThatCannotBeReadCountAsNeverFetched() = runProfileTest {
        logIn()
        database.statsWriteDao().replace(testViewer.id, json = """{"anime":{}}""", fetchedAt = TestStart)
        assertNull(repository.storedStats().first())
        remote.enqueueStats(Result.success(ViewerStats(testViewer.id, new)))

        repository.stats().test {
            awaitUntil(Cached.Content(new, refreshing = false))
        }
    }

    private fun runProfileTest(test: suspend ProfileTest.() -> Unit): TestResult = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val database = inMemoryAppDatabase(dispatchers)
        val remote = ScriptedProfileRemoteDataSource(testClock())
        ProfileTest(this, database, remote, ProfileRepositoryImpl(remote, database, testClock(), dispatchers)).test()
        database.close()
    }

    private class ProfileTest(
        val scope: TestScope,
        val database: AppDatabase,
        val remote: ScriptedProfileRemoteDataSource,
        val repository: ProfileRepositoryImpl,
    ) {
        suspend fun logIn() = database.viewerWriteDao().replace(testViewer)

        /** An anime of which only the [status] and the score are known. */
        suspend fun addToLibrary(mediaId: Int, status: MediaListStatus, scoreRaw: Int) {
            database.catalogueDao().upsert(media = listOf(animeCard(mediaId)))
            database.libraryWriteDao().upsert(listOf(libraryRows(mediaId, status, scoreRaw)))
        }

        /** Has the repository fetch and store [stats], as an earlier visit did, and forgets the call. */
        suspend fun store(stats: Stats) {
            val before = ScriptedProfileRemoteDataSource(scope.testClock())
            before.enqueueStats(Result.success(ViewerStats(testViewer.id, stats)))
            val dispatchers = TestDispatcherProvider(StandardTestDispatcher(scope.testScheduler))
            ProfileRepositoryImpl(before, database, scope.testClock(), dispatchers).stats()
                .first { it is Cached.Content && !it.refreshing }
        }

        /**
         * Waits for [expected]. The new row and the end of the fetch arrive one after the other, so states between them
         * may show, but never a failure in place of what is stored.
         */
        suspend fun ReceiveTurbine<Cached<Stats>>.awaitUntil(expected: Cached<Stats>) {
            while (true) {
                val state = awaitItem()
                if (state == expected) return
                if (state != Cached.Loading) assertIs<Cached.Content<Stats>>(state)
            }
        }
    }
}
