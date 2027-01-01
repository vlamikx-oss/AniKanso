// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibraryEntryRows
import dev.vlamikx.anikanso.core.database.LibraryMediaEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.media.domain.MediaEntry
import dev.vlamikx.anikanso.feature.media.domain.MediaTracking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the Library has of the title of a page, on real Room. */
class MediaTrackingTest {

    @Test
    fun theEntryIsReadInTheViewersScoreFormatOnceTheLibraryIsFetched() = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        database.viewerWriteDao().replace(testViewer.copy(scoreFormat = ScoreFormat.POINT_5))
        database.catalogueDao().upsert(
            media = listOf(card.copy(nextAiringEpisode = AiringEpisode(episode = 7, TestStart)), card.copy(id = 2)),
        )
        val repository = MediaRepositoryImpl(ScriptedMediaRemoteDataSource(testClock()), database, testClock())

        repository.tracking(card.id).test {
            assertEquals(MediaTracking(entry = null, isFetched = false), awaitItem())

            database.libraryWriteDao().setSync(LibrarySyncEntity(newestUpdatedAt = null, lastFullFetchAt = TestStart))
            assertEquals(MediaTracking(entry = null, isFetched = true), awaitItem())

            // Another title's entry is none of this one's.
            database.store(mediaId = 2)
            database.store(card.id)
            val entry = MediaEntry(MediaListStatus.CURRENT, 5, 70, ScoreFormat.POINT_5, airedEpisodes = 6)
            assertEquals(MediaTracking(entry, isFetched = true), awaitItem())

            val aired = listOf(AiringScheduleEntity(card.id, episode = 7, TestStart))
            database.airingScheduleWriteDao().replace(from = TestStart, keptSince = TestStart, aired)
            val withNew = entry.copy(airedEpisodes = 7)
            assertEquals(MediaTracking(withNew, isFetched = true), awaitItem())

            database.viewerWriteDao().setScoreFormat(testViewer.id, ScoreFormat.POINT_3)
            assertEquals(MediaTracking(withNew.copy(scoreFormat = ScoreFormat.POINT_3), isFetched = true), awaitItem())

            database.libraryWriteDao().delete(listOf(card.id))
            assertEquals(MediaTracking(entry = null, isFetched = true), awaitItem())
        }
        database.close()
    }

    private suspend fun AppDatabase.store(mediaId: Int) {
        val entry = LibraryEntryEntity(
            mediaId = mediaId,
            entryId = mediaId,
            status = MediaListStatus.CURRENT,
            scoreRaw = 70,
            progress = 5,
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
        )
        val media = LibraryMediaEntity(mediaId = mediaId, synonyms = emptyList(), searchText = "")
        libraryWriteDao().upsert(listOf(LibraryEntryRows(entry, media, genres = emptySet(), customLists = emptySet())))
    }
}
