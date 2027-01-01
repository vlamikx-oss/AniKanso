// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.library.api.LibraryEpisode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** What other Features learn of the stored schedule, on a real database (ADR-0075). */
class AiringEpisodesImplTest {

    @Test
    fun eachEpisodeHasWhatItsEntryAndItsMediaSayInTheOrderTheyAir() = airingEpisodesTest { database, airing ->
        val watched = libraryEntry(mediaId = 1)
        val planned = libraryEntry(mediaId = 2).edited { copy(status = MediaListStatus.PLANNING, progress = 0) }
        database.store(watched, planned.copy(media = planned.media.copy(episodes = null)))
        database.airs(mediaId = 1, episode = 5, TestStart + 7.days)
        database.airs(mediaId = 2, episode = 1, TestStart + 1.hours)
        database.airs(mediaId = 1, episode = 4, TestStart - 1.hours)

        val episodes = airing.episodes.first()

        val fifth = LibraryEpisode(
            mediaId = 1,
            episode = 5,
            airingAt = TestStart + 7.days,
            status = MediaListStatus.CURRENT,
            progress = 3,
            title = watched.media.title,
            episodes = 12,
            cover = watched.media.cover,
            isAdult = false,
        )
        val premiere = LibraryEpisode(
            mediaId = 2,
            episode = 1,
            airingAt = TestStart + 1.hours,
            status = MediaListStatus.PLANNING,
            progress = 0,
            title = planned.media.title,
            episodes = null,
            cover = planned.media.cover,
            isAdult = false,
        )
        assertEquals(listOf(fifth.copy(episode = 4, airingAt = TestStart - 1.hours), premiere, fifth), episodes)
    }

    @Test
    fun anAdultTitleIsThereOnlyWhileTheViewerShowsAdultContent() = airingEpisodesTest { database, airing ->
        val adult = libraryEntry(mediaId = 1)
        database.store(adult.copy(media = adult.media.copy(isAdult = true)))
        database.airs(mediaId = 1, episode = 4, TestStart)

        airing.episodes.test {
            assertEquals(emptyList(), awaitItem())

            database.viewerWriteDao().setDisplayAdultContent(id = 7, shown = true)
            assertEquals(listOf(true), awaitItem().map { it.isAdult })

            database.viewerWriteDao().setDisplayAdultContent(id = 7, shown = false)
            assertEquals(emptyList(), awaitItem())
        }
    }

    @Test
    fun itFollowsTheEntryUntilItIsGone() = airingEpisodesTest { database, airing ->
        database.store(libraryEntry(mediaId = 1))
        database.airs(mediaId = 1, episode = 4, TestStart)

        airing.episodes.test {
            assertEquals(listOf(3), awaitItem().map { it.progress })

            database.store(libraryEntry(mediaId = 1).edited { copy(progress = 4) })
            assertEquals(listOf(4), awaitItem().map { it.progress })

            // Its episodes stay in the table, for an undo.
            database.libraryWriteDao().delete(listOf(1))
            assertEquals(emptyList(), awaitItem())
            assertEquals(1, database.airingScheduleDao().episodes().first().size)
        }
    }

    @Test
    fun aGuestHasNone() = airingEpisodesTest { database, airing ->
        database.store(libraryEntry(mediaId = 1))
        database.airs(mediaId = 1, episode = 4, TestStart)

        database.sessionDataDao().wipe()

        assertEquals(emptyList(), airing.episodes.first())
    }

    private fun airingEpisodesTest(test: suspend (AppDatabase, AiringEpisodesImpl) -> Unit): TestResult = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val database = inMemoryAppDatabase(dispatchers)
        try {
            database.viewerWriteDao().replace(viewer(id = 7))
            test(database, AiringEpisodesImpl(database, dispatchers))
        } finally {
            database.close()
        }
    }

    private suspend fun AppDatabase.store(vararg entries: RemoteLibraryEntry) =
        LibraryStore(this, UndoableRemovals()).write(viewerId = 7, entries.toList(), sync = null).getOrThrow()

    private suspend fun AppDatabase.airs(mediaId: Int, episode: Int, at: Instant) =
        airingScheduleWriteDao().upsert(listOf(AiringScheduleEntity(mediaId, episode, at)))
}
