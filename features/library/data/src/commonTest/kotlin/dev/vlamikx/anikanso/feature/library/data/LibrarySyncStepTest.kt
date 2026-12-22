// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.MediaType.ANIME
import dev.vlamikx.anikanso.core.model.MediaType.MANGA
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Companion.EntryDeletedElsewhere
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Companion.RefusedToken
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Companion.RejectedEdit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The Library step on a real database, with AniList's answers scripted (ADR-0072). */
class LibrarySyncStepTest {

    private val background = SyncContext(viewerId = 7, startedByPerson = false, firstAfterLogin = false, full = false)
    private val person = background.copy(startedByPerson = true, full = true)

    @Test
    fun theFirstSyncStoresBothTypesChunkByChunk() = runStepTest {
        val inCustomList = libraryEntry(mediaId = 1, customLists = setOf("First", "Second"))
        // It is in its status list and in both Custom lists, so it comes again, even in the next chunk.
        answerChunk(inCustomList, libraryEntry(mediaId = 2), inCustomList, hasNext = true)
        answerChunk(inCustomList, libraryEntry(mediaId = 3))
        answerChunk(libraryEntry(mediaId = 4, type = MANGA, updatedAt = TestStart + 5.minutes))

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(
            listOf(ANIME to 1, ANIME to 2, MANGA to 1).map { (type, chunk) ->
                Call.Chunk(viewerId = 7, type, chunk, Lane.Later, TestStart)
            },
            remote.calls,
        )
        assertEquals(setOf(1, 2, 3), database.storedIds(ANIME))
        assertEquals(setOf(4), database.storedIds(MANGA))
        val stored = database.libraryDao().entries(ANIME, showAdult = false).first().first { it.entry.mediaId == 1 }
        assertEquals(inCustomList.entry, stored.entry)
        assertEquals(inCustomList.media, stored.media.toCard())
        assertEquals(LibrarySyncEntity(TestStart + 5.minutes, lastFullFetchAt = TestStart), database.sync())
    }

    @Test
    fun whatTheSearchReadsIsFoldedOnePerLine() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1, customLists = setOf("First")))

        assertEquals(listOf("pokemon 1\nポケモン\npocket monsters"), database.texts("SELECT searchText FROM library_media"))
        assertEquals(listOf("""["Pocket Monsters"]"""), database.texts("SELECT synonyms FROM library_media"))
        assertEquals(
            listOf("Action", "Drama"),
            database.texts("SELECT genre FROM library_media_genre WHERE mediaId = 1 ORDER BY genre"),
        )
        assertEquals(
            listOf("First"),
            database.texts("SELECT listName FROM custom_list_membership WHERE mediaId = 1"),
        )
    }

    @Test
    fun anEntryAniListNoLongerHasIsDeletedAndAHiddenOneIsKept() = runStepTest {
        val hidden = libraryEntry(mediaId = 2).let { it.copy(entry = it.entry.copy(hiddenFromStatusLists = true)) }
        fetchAll(libraryEntry(mediaId = 1), hidden, libraryEntry(mediaId = 3), libraryEntry(mediaId = 4))
        // The hidden one is in no list at all, so AniList gives it only when asked about it. It changed as well.
        val changed = hidden.copy(entry = hidden.entry.copy(progress = 9, updatedAt = TestStart + 1.hours))
        answerChunk(libraryEntry(mediaId = 1))
        answerChunk()
        // The app can't read the fourth, but AniList has it.
        remote.enqueueEntriesOf(Result.success(FoundEntries(listOf(changed), mediaIds = setOf(2, 4))))

        assertEquals(SyncOutcome.Done, step.run(person))

        assertEquals(Call.EntriesOf(7, listOf(2, 3, 4), Lane.Now, TestStart), remote.calls.last())
        assertEquals(setOf(1, 2, 4), database.storedIds(ANIME))
        assertEquals(
            changed.entry,
            database.libraryDao().entries(ANIME, false).first().single {
                it.media.id == 2
            }.entry,
        )
        for (table in listOf("library_media", "library_media_genre")) {
            assertEquals(listOf("1", "2", "4"), database.texts("SELECT DISTINCT mediaId FROM $table ORDER BY mediaId"))
        }
        assertEquals(TestStart + 1.hours, database.sync()?.newestUpdatedAt)
    }

    @Test
    fun entriesNotReceivedAreAskedForFiftyAtATime() = runStepTest {
        fetchAll(*(1..120).map { libraryEntry(it) }.toTypedArray())
        repeat(2) { answerChunk() }
        repeat(3) { remote.enqueueEntriesOf(Result.success(FoundEntries(emptyList(), emptySet()))) }

        assertEquals(SyncOutcome.Done, step.run(person))

        val asked = remote.calls.filterIsInstance<Call.EntriesOf>().map { it.mediaIds }
        assertEquals(listOf(50, 50, 20), asked.map { it.size })
        assertEquals((1..120).toList(), asked.flatten().sorted())
        assertEquals(emptySet(), database.storedIds(ANIME))
        assertEquals(LibrarySyncEntity(newestUpdatedAt = null, lastFullFetchAt = TestStart), database.sync())
    }

    @Test
    fun aLaterFullFetchTakesOverWhatChanged() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1, customLists = setOf("First")))
        // Deleted and added again elsewhere: another entry of the same media.
        val again = libraryEntry(mediaId = 1, customLists = setOf("Second")).let {
            it.copy(entry = it.entry.copy(entryId = 9, status = MediaListStatus.PAUSED))
        }

        fetchAll(again)

        assertEquals(again.entry, database.libraryDao().entries(ANIME, showAdult = false).first().single().entry)
        assertEquals(listOf("Second"), database.texts("SELECT listName FROM custom_list_membership"))
    }

    @Test
    fun aMediaRemovedAndAddedAgainDuringTheFetchKeepsItsNewerEntry() = runStepTest {
        val removed = libraryEntry(mediaId = 1, customLists = setOf("First"))
        val again = removed.copy(entry = removed.entry.copy(entryId = removed.entry.entryId + 1, progress = 0))
        answerChunk(again, hasNext = true)
        answerChunk(removed)
        answerChunk()

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(again.entry, database.libraryDao().entries(ANIME, showAdult = false).first().single().entry)
    }

    @Test
    fun nothingIsStoredForAViewerWhoLoggedOutMeanwhile() = runStepTest {
        database.sessionDataDao().wipe()
        answerChunk(libraryEntry(mediaId = 1))
        answerChunk()

        assertIs<SyncOutcome.Rejected>(step.run(person))

        assertEquals(emptyList(), database.libraryWriteDao().mediaIds())
        assertNull(database.sync())

        database.viewerWriteDao().replace(viewer(id = 8))
        repeat(2) { answerChunk() }
        assertIs<SyncOutcome.Rejected>(step.run(person))
        assertNull(database.sync())
    }

    @Test
    fun theFullFetchIsDueAfterALoginForAPersonAndOnceADay() = runStepTest {
        suspend fun fetches(context: SyncContext): Boolean {
            val before = remote.calls.size
            repeat(2) { answerChunk() }
            assertEquals(SyncOutcome.Done, step.run(context))
            // The answers nobody asked for would go to the next Sync.
            remote.dropAnswers()
            return remote.calls.size > before
        }
        assertEquals(true, fetches(background), "none yet")
        assertEquals(false, fetches(background), "just fetched")
        assertEquals(true, fetches(background.copy(firstAfterLogin = true, full = true)), "login")
        assertEquals(true, fetches(person), "a person")

        delay(24.hours - 1.seconds)
        assertEquals(false, fetches(background), "a second short of a day")
        delay(1.seconds)
        assertEquals(true, fetches(background), "a day")

        database.libraryWriteDao().setSync(LibrarySyncEntity(null, lastFullFetchAt = TestStart + 1_000.hours))
        assertEquals(true, fetches(background), "from the future")
    }

    @Test
    fun itAsksInTheLaneOfTheSync() = runStepTest {
        for (context in listOf(background, person, background.copy(firstAfterLogin = true, full = true))) {
            repeat(2) { answerChunk() }
            step.run(context)
        }

        assertEquals(
            listOf(Lane.Later, Lane.Later, Lane.Now, Lane.Now, Lane.Now, Lane.Now),
            remote.calls.map { (it as Call.Chunk).lane },
        )
    }

    @Test
    fun aFailureHalfwayStoresNothingAndSaysWhatItMeansForTheSync() = runStepTest {
        val outcomes = mapOf(
            AppError.Network() to TemporaryFailure(Reason.Offline),
            AppError.NotAnswering() to TemporaryFailure(Reason.NotAnswering),
            RefusedToken to SyncOutcome.TokenRefused,
            EntryDeletedElsewhere to SyncOutcome.Rejected(EntryDeletedElsewhere),
            RejectedEdit to SyncOutcome.Rejected(RejectedEdit),
        )
        for ((failure, outcome) in outcomes) {
            answerChunk(libraryEntry(mediaId = 1))
            remote.enqueueChunk(Result.failure(failure))

            assertEquals(outcome, step.run(background))

            assertEquals(emptyList(), database.libraryWriteDao().mediaIds())
            assertNull(database.sync())
        }
    }

    @Test
    fun aCheckThatFailsKeepsEveryEntryAndIsDueAgain() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1), libraryEntry(mediaId = 2))
        delay(25.hours)
        answerChunk(libraryEntry(mediaId = 1), libraryEntry(mediaId = 3))
        answerChunk()
        remote.enqueueEntriesOf(Result.failure(AppError.Network()))

        assertEquals(TemporaryFailure(Reason.Offline), step.run(background))

        assertEquals(setOf(1, 2, 3), database.storedIds(ANIME))
        assertEquals(TestStart, database.sync()?.lastFullFetchAt)

        answerChunk(libraryEntry(mediaId = 1), libraryEntry(mediaId = 3))
        answerChunk()
        remote.enqueueEntriesOf(Result.success(FoundEntries(emptyList(), emptySet())))
        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(setOf(1, 3), database.storedIds(ANIME))
        assertEquals(TestStart + 25.hours, database.sync()?.lastFullFetchAt)
    }

    private fun runStepTest(test: suspend StepTest.() -> Unit): TestResult = runTest {
        val clock = testClock()
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        val remote = ScriptedLibraryRemoteDataSource(clock)
        val step = LibrarySyncStep(LibraryFullFetch(remote, database, clock), database, clock)
        try {
            database.viewerWriteDao().replace(viewer(id = 7))
            StepTest(step, remote, database).test()
        } finally {
            database.close()
        }
    }

    private class StepTest(
        val step: LibrarySyncStep,
        val remote: ScriptedLibraryRemoteDataSource,
        val database: AppDatabase,
    ) {
        fun answerChunk(vararg entries: RemoteLibraryEntry, hasNext: Boolean = false) =
            remote.enqueueChunk(Result.success(LibraryChunk(entries.toList(), hasNext)))

        /** Runs a Sync that finds these anime and no manga. */
        suspend fun fetchAll(vararg anime: RemoteLibraryEntry) {
            answerChunk(*anime)
            answerChunk()
            assertEquals(
                SyncOutcome.Done,
                step.run(SyncContext(viewerId = 7, startedByPerson = false, firstAfterLogin = true, full = true)),
            )
        }
    }
}

private suspend fun AppDatabase.storedIds(type: MediaType): Set<Int> =
    libraryDao().entries(type, showAdult = true).first().map { it.entry.mediaId }.toSet()

private suspend fun AppDatabase.sync(): LibrarySyncEntity? = libraryDao().sync().first()
