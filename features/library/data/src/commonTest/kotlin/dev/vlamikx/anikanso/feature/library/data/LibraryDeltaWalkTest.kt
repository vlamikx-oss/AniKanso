// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaType.ANIME
import dev.vlamikx.anikanso.core.model.MediaType.MANGA
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.library.data.LibraryRemoteDataSource.Companion.MAX_PAGES
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Call
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What a Sync does when no full fetch is due: it walks the entries, the last changed first (ADR-0072). */
class LibraryDeltaWalkTest {

    private val older = libraryEntry(mediaId = 1, updatedAt = TestStart - 1.hours)
    private val newest = libraryEntry(mediaId = 2)

    @Test
    fun anUnchangedLibraryCostsOneRequest() = runStepTest {
        fetchAll(older, newest)
        val before = database.sync()
        val asked = remote.calls.size
        delay(6.hours)
        answerPage(newest, older, hasNext = true)

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(
            listOf<Call>(Call.Page(viewerId = 7, page = 1, Lane.Later, TestStart + 6.hours)),
            remote.calls.drop(asked),
        )
        assertEquals(setOf(1, 2), database.storedIds(ANIME))
        assertEquals(before, database.sync())
    }

    @Test
    fun itReadsEntriesAsOldAsTheMarkerAgainAndStopsAtTheFirstOlderOne() = runStepTest {
        fetchAll(older, newest)
        val sameSecond = newest.withProgress(9)
        answerPage(sameSecond, older.withProgress(9), hasNext = true)

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(sameSecond.entry, storedEntry(2))
        assertEquals(older.entry, storedEntry(1))
    }

    @Test
    fun everythingAboutAChangedEntryIsStoredAndTheMarkerMoves() = runStepTest {
        fetchAll(older, libraryEntry(mediaId = 2, customLists = setOf("First")))
        val changed = libraryEntry(mediaId = 2, updatedAt = TestStart + 5.minutes, customLists = setOf("Second")).let {
            it.copy(media = it.media.copy(episodes = 24, genres = listOf("Comedy")), synonyms = listOf("Élan"))
        }
        val added = libraryEntry(mediaId = 3, type = MANGA, updatedAt = TestStart + 4.minutes)
        answerPage(changed, added, older)

        assertEquals(SyncOutcome.Done, step.run(background))

        val stored = database.libraryDao().entries(ANIME, showAdult = false).first().single { it.media.id == 2 }
        assertEquals(changed.entry, stored.entry)
        assertEquals(changed.media, stored.media.toCard())
        assertEquals(
            listOf("pokemon 2\nポケモン\nelan"),
            database.texts("SELECT searchText FROM library_media WHERE mediaId = 2"),
        )
        assertEquals(listOf("Comedy"), database.texts("SELECT genre FROM library_media_genre WHERE mediaId = 2"))
        assertEquals(listOf("Second"), database.texts("SELECT listName FROM custom_list_membership"))
        assertEquals(setOf(3), database.storedIds(MANGA))
        assertEquals(LibrarySyncEntity(TestStart + 5.minutes, lastFullFetchAt = TestStart), database.sync())
    }

    @Test
    fun itGoesOnToTheNextPageUntilItFindsAnOlderEntry() = runStepTest {
        fetchAll(older, newest)
        val asked = remote.calls.size
        answerPage(libraryEntry(mediaId = 3, updatedAt = TestStart + 3.minutes), hasNext = true)
        answerPage(libraryEntry(mediaId = 4, updatedAt = TestStart + 2.minutes), hasNext = true)
        answerPage(newest, older, hasNext = true)

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(listOf(1, 2, 3), remote.calls.drop(asked).map { (it as Call.Page).page })
        assertEquals(setOf(1, 2, 3, 4), database.storedIds(ANIME))
        assertEquals(TestStart + 3.minutes, database.sync()?.newestUpdatedAt)
    }

    @Test
    fun aWalkThatStopsHalfwayLeavesTheMarkerAndTheNextOneGetsTheRest() = runStepTest {
        fetchAll(older, newest)
        val before = database.sync()
        val first = libraryEntry(mediaId = 3, updatedAt = TestStart + 3.minutes)
        val second = libraryEntry(mediaId = 4, updatedAt = TestStart + 2.minutes)
        answerPage(first, hasNext = true)
        remote.enqueuePage(Result.failure(AppError.Network()))

        assertEquals(TemporaryFailure(Reason.Offline), step.run(background))

        assertEquals(setOf(1, 2, 3), database.storedIds(ANIME))
        // The fourth isn't stored, so the marker is still older than its change.
        assertEquals(before, database.sync())

        answerPage(first, hasNext = true)
        answerPage(second, newest, older)
        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(setOf(1, 2, 3, 4), database.storedIds(ANIME))
        assertEquals(TestStart + 3.minutes, database.sync()?.newestUpdatedAt)
    }

    @Test
    fun aWalkThatWouldPassAniListsLastPageBecomesAFullFetch() = runStepTest {
        fetchAll(older, newest)
        delay(1.hours)
        val asked = remote.calls.size
        val changed = libraryEntry(mediaId = 3, updatedAt = TestStart + 1.minutes)
        repeat(MAX_PAGES) { answerPage(changed, hasNext = true) }
        answerChunk(older, newest, changed)
        answerChunk()

        assertEquals(SyncOutcome.Done, step.run(background))

        val calls = remote.calls.drop(asked)
        assertEquals((1..MAX_PAGES).toList(), calls.filterIsInstance<Call.Page>().map { it.page })
        assertEquals(listOf(ANIME, MANGA), calls.filterIsInstance<Call.Chunk>().map { it.type })
        assertEquals(LibrarySyncEntity(TestStart + 1.minutes, lastFullFetchAt = TestStart + 1.hours), database.sync())
    }

    @Test
    fun onAniListsLastPageOnlyAnOlderEntryEndsAWalkAndTheMarkerStaysUntilTheFullFetch() = runStepTest {
        fetchAll(older, newest)
        val before = database.sync()
        val changed = libraryEntry(mediaId = 3, updatedAt = TestStart + 1.minutes)
        repeat(MAX_PAGES - 1) { answerPage(changed, hasNext = true) }
        // AniList may say so because no page can follow.
        answerPage(changed, hasNext = false)
        remote.enqueueChunk(Result.failure(AppError.Network()))

        assertEquals(TemporaryFailure(Reason.Offline), step.run(background))

        assertIs<Call.Chunk>(remote.calls.last())
        assertEquals(before, database.sync())
    }

    @Test
    fun aWalkThatFindsAnOlderEntryOnAniListsLastPageIsEnough() = runStepTest {
        fetchAll(older, newest)
        repeat(MAX_PAGES - 1) { answerPage(newest, hasNext = true) }
        answerPage(newest, older, hasNext = false)

        assertEquals(SyncOutcome.Done, step.run(background))

        assertIs<Call.Page>(remote.calls.last())
    }

    @Test
    fun theLastPageAndTheMarkerAreStoredTogetherOrNotAtAll() = runStepTest {
        fetchAll(older, newest)
        val before = database.sync()
        database.useWriterConnection {
            it.executeSQL(
                "CREATE TRIGGER fail BEFORE UPDATE ON library_sync BEGIN SELECT RAISE(ABORT, 'the app dies'); END",
            )
        }
        answerPage(libraryEntry(mediaId = 3, updatedAt = TestStart + 1.minutes), older)

        assertFails { step.run(background) }

        assertEquals(setOf(1, 2), database.storedIds(ANIME))
        assertEquals(before, database.sync())
    }

    @Test
    fun itFindsWhatChangedDuringTheFullFetchBeforeIt() = runStepTest {
        remote.answersAfter = 10.seconds
        // The anime changes right after its answer, and the manga while its own is on the way.
        val anime = libraryEntry(mediaId = 1, updatedAt = TestStart - 1.hours)
        val manga = libraryEntry(mediaId = 4, type = MANGA, updatedAt = TestStart + 15.seconds)
        val changedAnime = libraryEntry(mediaId = 1, updatedAt = TestStart + 12.seconds).withProgress(9)
        answerChunk(anime)
        answerChunk(manga)
        assertEquals(SyncOutcome.Done, step.run(background))
        answerPage(manga, changedAnime)

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(changedAnime.entry, storedEntry(1))
        assertEquals(TestStart + 15.seconds, database.sync()?.newestUpdatedAt)
    }

    @Test
    fun withNoMarkerItWalksToTheEnd() = runStepTest {
        fetchAll()
        val untimed = libraryEntry(mediaId = 3).withoutTime()
        answerPage(newest, hasNext = true)
        answerPage(older, untimed)

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(setOf(1, 2, 3), database.storedIds(ANIME))
        assertEquals(TestStart, database.sync()?.newestUpdatedAt)
    }

    @Test
    fun anEntryWithoutATimeIsOlderThanTheMarker() = runStepTest {
        fetchAll(newest)
        answerPage(newest, libraryEntry(mediaId = 3).withoutTime(), hasNext = true)

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(setOf(2), database.storedIds(ANIME))
    }

    @Test
    fun aDeletedEntryStaysUntilAFullFetchAndTheMarkerNeverMovesBack() = runStepTest {
        fetchAll(older, newest)
        answerPage(older)

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(setOf(1, 2), database.storedIds(ANIME))
        assertEquals(TestStart, database.sync()?.newestUpdatedAt)

        delay(24.hours)
        answerChunk(older)
        answerChunk()
        remote.enqueueEntriesOf(Result.success(FoundEntries(emptyList(), emptySet())))
        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(setOf(1), database.storedIds(ANIME))
    }

    @Test
    fun aMediaThatComesTwiceKeepsItsNewerEntry() = runStepTest {
        fetchAll(older)
        val removed = libraryEntry(mediaId = 2, updatedAt = TestStart + 1.seconds)
        val again = removed.copy(entry = removed.entry.copy(entryId = removed.entry.entryId + 1))
        answerPage(again, removed, older)

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(again.entry, storedEntry(2))
    }

    @Test
    fun nothingIsStoredForSomeoneElse() = runStepTest {
        fetchAll(older)
        val before = database.sync()
        database.viewerWriteDao().replace(viewer(id = 8))
        answerPage(libraryEntry(mediaId = 3, updatedAt = TestStart + 1.minutes))

        assertIs<SyncOutcome.Rejected>(step.run(background))

        assertEquals(setOf(1), database.storedIds(ANIME))
        assertEquals(before, database.sync())
    }

    private suspend fun StepTest.storedEntry(mediaId: Int) =
        database.libraryDao().entries(ANIME, showAdult = false).first().single { it.media.id == mediaId }.entry

    private fun RemoteLibraryEntry.withProgress(progress: Int) = copy(entry = entry.copy(progress = progress))

    private fun RemoteLibraryEntry.withoutTime() = copy(entry = entry.copy(updatedAt = null))
}
