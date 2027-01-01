// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.data

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibraryEntryRows
import dev.vlamikx.anikanso.core.database.LibraryMediaEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.PendingEditEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.home.domain.HomeEntry
import dev.vlamikx.anikanso.feature.home.domain.HomeLibrary
import dev.vlamikx.anikanso.feature.home.domain.HomeSection
import dev.vlamikx.anikanso.feature.home.domain.sections
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class HomeRepositoryImplTest {

    @Test
    fun thereIsNoLibraryUntilTheFirstFullFetch() = runRepositoryTest {
        store(anime(id = 1))

        repository.library().test {
            assertNull(awaitItem())

            fetchedOnce()

            assertEquals(listOf(1), assertNotNull(awaitItem()).ids())
        }
    }

    @Test
    fun itReadsWhatIsInProgressOfBothTypesAndTheHeldOnes() = runRepositoryTest {
        fetchedOnce()
        for ((index, status) in MediaListStatus.entries.withIndex()) {
            store(anime(id = index + 1), status)
            store(anime(id = index + 11).copy(type = MediaType.MANGA), status)
        }
        val idsOf = { status: MediaListStatus -> listOf(status.ordinal + 1, status.ordinal + 11) }
        val inProgress = idsOf(MediaListStatus.CURRENT) + idsOf(MediaListStatus.REPEATING)
        val completed = MediaListStatus.COMPLETED.ordinal + 1

        assertEquals(inProgress.toSet(), library().ids().toSet())
        assertEquals((inProgress + completed).toSet(), library(held = setOf(completed, 1)).ids().toSet())
    }

    @Test
    fun anEntryThatOnlyItsCustomListsShowIsReadToo() = runRepositoryTest {
        fetchedOnce()
        store(anime(id = 1)) { copy(hiddenFromStatusLists = true) }

        assertEquals(listOf(1), library().ids())
    }

    @Test
    fun anEntryHasItsFactsAndTheTimesOfItsLastChanges() = runRepositoryTest {
        fetchedOnce()
        val airing = anime(id = 1).copy(nextAiringEpisode = AiringEpisode(8, TestStart + 1.minutes))
        store(airing)
        val edits = listOf(PendingField.PROGRESS to 1.minutes, PendingField.STATUS to 2.minutes)
        database.libraryEditWriteDao().upsertPending(
            edits.map { (field, after) -> PendingEditEntity(1, field, base = null, value = "3", TestStart + after) },
        )

        val expected = HomeEntry(
            media = airing,
            status = MediaListStatus.CURRENT,
            progress = 3,
            scoreRaw = 85,
            airedEpisodes = 7,
            updatedAt = TestStart,
            editedAt = TestStart + 2.minutes,
        )
        assertEquals(
            HomeLibrary(isEmpty = false, listOf(expected), TitleLanguage.ENGLISH, ScoreFormat.POINT_5),
            library(),
        )
    }

    @Test
    fun aCaughtUpTitleHasANewEpisodeOnTheNextVisitAfterItAired() = runRepositoryTest {
        fetchedOnce()
        store(anime(id = 1).copy(nextAiringEpisode = AiringEpisode(4, TestStart + 1.hours)))
        val following = AiringEpisode(5, TestStart + 7.days)
        val episodes = listOf(
            AiringScheduleEntity(mediaId = 1, episode = 4, TestStart + 1.hours),
            AiringScheduleEntity(mediaId = 1, following.episode, following.airingAt),
        )
        database.airingScheduleWriteDao().replace(from = TestStart, keptSince = TestStart, episodes)
        assertEquals(setOf(HomeSection.Airing), library().sections().keys)

        delay(1.hours)

        val sections = library().sections()
        assertEquals(setOf(HomeSection.NewEpisodes), sections.keys)
        val entry = sections.values.single().single()
        assertEquals(4 to following, entry.airedEpisodes to entry.media.nextAiringEpisode)
    }

    @Test
    fun anEpisodeThatAirsIsNewWhileHomeIsOnScreen() = runRepositoryTest {
        fetchedOnce()
        store(anime(id = 1))
        val next = AiringScheduleEntity(mediaId = 1, episode = 4, TestStart + 1.hours)
        database.airingScheduleWriteDao().replace(from = TestStart, keptSince = TestStart, listOf(next))

        repository.library().test {
            assertEquals(3, assertNotNull(awaitItem()).entries.single().airedEpisodes)
            assertEquals(4, assertNotNull(awaitItem()).entries.single().airedEpisodes)
        }
    }

    @Test
    fun aLibraryWithNothingInProgressIsNotEmpty() = runRepositoryTest {
        fetchedOnce()
        assertEquals(true, library().isEmpty)

        store(anime(id = 1), MediaListStatus.COMPLETED)

        assertEquals(false, library().isEmpty)
        assertEquals(emptyList(), library().ids())
    }

    @Test
    fun adultEntriesAreThereOnlyWhenTheViewerShowsThem() = runRepositoryTest {
        fetchedOnce()
        store(anime(id = 1).copy(isAdult = true))

        repository.library(held = setOf(1)).test {
            assertEquals(true, assertNotNull(awaitItem()).isEmpty)

            database.viewerWriteDao().setDisplayAdultContent(id = 7, shown = true)

            assertEquals(listOf(1), assertNotNull(awaitItem()).ids())
        }
    }

    private class RepositoryTest(val database: AppDatabase, val repository: HomeRepositoryImpl) {

        suspend fun library(held: Set<Int> = emptySet()): HomeLibrary = assertNotNull(repository.library(held).first())

        suspend fun fetchedOnce() =
            database.libraryWriteDao().setSync(LibrarySyncEntity(newestUpdatedAt = null, lastFullFetchAt = TestStart))

        suspend fun store(
            media: MediaCard,
            status: MediaListStatus = MediaListStatus.CURRENT,
            change: LibraryEntryEntity.() -> LibraryEntryEntity = { this },
        ) {
            database.catalogueDao().upsert(media = listOf(media))
            val rows = LibraryEntryRows(
                entry = entry(media.id, status).change(),
                media = LibraryMediaEntity(mediaId = media.id, synonyms = emptyList(), searchText = ""),
                genres = emptySet(),
                customLists = emptySet(),
            )
            database.libraryWriteDao().upsert(listOf(rows))
        }
    }

    private fun runRepositoryTest(test: suspend RepositoryTest.() -> Unit): TestResult = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val database = inMemoryAppDatabase(dispatchers)
        try {
            database.viewerWriteDao().replace(TestViewer)
            RepositoryTest(database, HomeRepositoryImpl(database, dispatchers, testClock())).test()
        } finally {
            database.close()
        }
    }

    private fun HomeLibrary.ids() = entries.map { it.media.id }
}

private val TestViewer = ViewerEntity(
    id = 7,
    name = "Viewer",
    avatarMedium = null,
    avatarLarge = null,
    bannerImage = null,
    siteUrl = null,
    titleLanguage = TitleLanguage.ENGLISH,
    staffNameLanguage = StaffNameLanguage.ROMAJI,
    displayAdultContent = false,
    scoreFormat = ScoreFormat.POINT_5,
    animeCustomLists = emptyList(),
    mangaCustomLists = emptyList(),
    advancedScoringEnabled = false,
    advancedScoringSections = emptyList(),
)

private fun anime(id: Int) = MediaCard(
    id = id,
    type = MediaType.ANIME,
    format = null,
    status = MediaStatus.RELEASING,
    isAdult = false,
    title = MediaTitle(romaji = "Title $id", english = null, native = null),
    cover = MediaCover(medium = "m", large = "l", extraLarge = "xl", color = "#e49335"),
    episodes = 12,
    chapters = null,
    volumes = null,
    startYear = null,
    weightedScore = null,
    genres = emptyList(),
    nextAiringEpisode = null,
)

private fun entry(mediaId: Int, status: MediaListStatus) = LibraryEntryEntity(
    mediaId = mediaId,
    entryId = 100_000 + mediaId,
    status = status,
    scoreRaw = 85,
    progress = 3,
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
    createdAt = TestStart,
    updatedAt = TestStart,
)
