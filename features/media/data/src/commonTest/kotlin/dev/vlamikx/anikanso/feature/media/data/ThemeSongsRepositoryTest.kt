// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.THEME_SONGS_SECTION
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.media.data.ScriptedMediaRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.media.domain.ThemeSong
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
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

/** The openings and endings of an anime, on real Room and the virtual clock. */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class ThemeSongsRepositoryTest {

    private val fetched = StoredThemeSongs(
        listOf(
            StoredThemeSong(
                slug = "OP1",
                title = "Song",
                performers = listOf(StoredPerformer("Band"), StoredPerformer("Singer", `as` = "Mia")),
                entries = listOf(
                    StoredThemeEntry(1, "1-12", isSpoiler = false, isNsfw = false),
                    StoredThemeEntry(2, "13", isSpoiler = true, isNsfw = false),
                    StoredThemeEntry(3, null, isSpoiler = false, isNsfw = false),
                ),
                url = "https://animethemes.moe/anime/song/OP1",
            ),
        ),
    )

    /** One version that gives something away hides the whole song. */
    private val shown = listOf(
        ThemeSong("OP1", "Song", listOf("Band", "Singer"), "1–13", isSpoiler = true, fetched.songs.single().url),
    )

    @Test
    fun oneRequestFillsThemForAWeek() = runSongsTest {
        remote.enqueueThemeSongs(Result.success(fetched))
        assertEquals(shown, visit())
        assertEquals(TestStart, database.snapshotDao().section(card.id, THEME_SONGS_SECTION).first()?.fetchedAt)

        scope.advanceTimeBy(7.days - 1.milliseconds)
        visit()
        assertEquals(listOf<Call>(Call.ThemeSongs(card.id, TestStart)), remote.calls)

        scope.advanceTimeBy(1.milliseconds)
        remote.enqueueThemeSongs(Result.success(StoredThemeSongs()))
        assertEquals(emptyList(), visit())
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun anAnimeWithoutAnyIsNotAskedForAgain() = runSongsTest {
        remote.enqueueThemeSongs(Result.success(StoredThemeSongs()))

        assertEquals(emptyList(), visit())
        assertEquals(emptyList(), visit())

        assertEquals(1, remote.calls.size)
    }

    @Test
    fun aRefreshAsksAgainHoweverNewTheyAreAndAFailureKeepsThem() = runSongsTest {
        remote.enqueueThemeSongs(Result.success(fetched))
        visit()
        val offline = AppError.Network()
        remote.enqueueThemeSongs(Result.failure(offline))

        val kept = Cached.Content(shown, refreshing = false, failure = offline)
        assertEquals(kept, repository.themeSongs(card.id, refresh = true).first { it == kept })

        assertEquals(2, remote.calls.size)
        assertEquals(shown, visit())
    }

    @Test
    fun aFailureWithNothingStoredIsAskedAboutAgainOnTheNextVisit() = runSongsTest {
        val offline = AppError.Network()
        remote.enqueueThemeSongs(Result.failure(offline))
        assertEquals(Cached.Failed(offline), repository.themeSongs(card.id).first { it != Cached.Loading })

        remote.enqueueThemeSongs(Result.success(fetched))
        assertEquals(shown, visit())
    }

    @Test
    fun aMangaHasNoneAndNobodyIsAsked() = runSongsTest {
        database.catalogueDao().upsert(media = listOf(card.copy(id = 2, type = MediaType.MANGA)))

        for (refresh in listOf(false, true)) {
            assertEquals(Cached.Content(emptyList(), refreshing = false), repository.themeSongs(2, refresh).first())
        }

        scope.advanceUntilIdle()
        assertEquals(emptyList(), remote.calls)
    }

    @Test
    fun aTitleThatIsDeletedMeanwhileIsAFailureAndNoCrash() = runSongsTest {
        database.catalogueDao().upsert(media = listOf(card.copy(id = 3, isAdult = true)))
        val answer = remote.enqueueLateThemeSongs()
        repository.themeSongs(3).test {
            assertEquals(Cached.Loading, awaitItem())
            scope.advanceUntilIdle()

            database.sessionDataDao().wipe()
            answer.complete(Result.success(fetched))

            assertIs<Cached.Failed>(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun runSongsTest(test: suspend SongsTest.() -> Unit): TestResult = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        val remote = ScriptedMediaRemoteDataSource(testClock())
        database.catalogueDao().upsert(media = listOf(card))
        SongsTest(this, database, remote, MediaRepositoryImpl(remote, database, testClock())).test()
        database.close()
    }

    private class SongsTest(
        val scope: TestScope,
        val database: AppDatabase,
        val remote: ScriptedMediaRemoteDataSource,
        val repository: MediaRepositoryImpl,
    ) {
        /** What the page of [card] has once nothing more is on its way. */
        suspend fun visit(): List<ThemeSong>? {
            val settled = repository.themeSongs(card.id).first { it is Cached.Content && !it.refreshing }
            return (settled as? Cached.Content)?.value
        }
    }
}
