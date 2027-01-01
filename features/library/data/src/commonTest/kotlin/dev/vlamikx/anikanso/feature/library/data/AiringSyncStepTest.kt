// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Call
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The airing step on a real database, with AniList's answers scripted (ADR-0075). */
class AiringSyncStepTest {

    @Test
    fun itAsksFromTheStartOfTheLocalDayToAWeekAhead() = runAiringTest {
        store(libraryEntry(mediaId = 1))
        answer(episode(1, 5, TestStart + 1.hours))

        assertEquals(SyncOutcome.Done, step.run(person))

        // In the test's time zone it's 3 in the morning.
        val call = Call.Airing(listOf(1), TestStart - 3.hours, TestStart + 7.days, page = 1, Lane.Now, TestStart)
        assertEquals(listOf<Call>(call), remote.calls)
        assertEquals(setOf(episode(1, 5, TestStart + 1.hours)), stored())
    }

    @Test
    fun itAsksForWhatIsWatchedOrPlannedAndStillAirsOrWill() = runAiringTest {
        val followed = setOf(MediaListStatus.CURRENT, MediaListStatus.REPEATING, MediaListStatus.PLANNING)
        val airing = setOf(MediaStatus.RELEASING, MediaStatus.NOT_YET_RELEASED)
        val expected = mutableListOf<Int>()
        var mediaId = 0
        for (status in MediaListStatus.entries) {
            for (mediaStatus in MediaStatus.entries) {
                mediaId++
                val entry = libraryEntry(mediaId).edited { copy(status = status) }
                store(entry.copy(media = entry.media.copy(status = mediaStatus, isAdult = mediaId % 2 == 0)))
                if (status in followed && mediaStatus in airing) expected += mediaId
            }
        }
        store(libraryEntry(mediaId = 999, type = MediaType.MANGA))
        answer()

        step.run(background)

        val call = assertIs<Call.Airing>(remote.calls.single())
        assertEquals(expected, call.mediaIds.sorted())
        assertEquals(Lane.Later, call.lane)
    }

    @Test
    fun itAsksForNothingWhenNothingAirs() = runAiringTest {
        store(libraryEntry(mediaId = 1))
        answer(episode(1, 5, TestStart + 1.hours))
        step.run(background)
        store(libraryEntry(mediaId = 1).edited { copy(status = MediaListStatus.DROPPED) })

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(1, remote.calls.size)
        assertEquals(emptySet(), stored())
    }

    @Test
    fun everyPageIsStored() = runAiringTest {
        store(libraryEntry(mediaId = 1))
        answer(episode(1, 5, TestStart), hasNext = true)
        answer(episode(1, 6, TestStart + 1.days))

        step.run(background)

        assertEquals(listOf(1, 2), remote.calls.map { assertIs<Call.Airing>(it).page })
        assertEquals(setOf(5, 6), stored().map { it.episode }.toSet())
    }

    @Test
    fun whatAiredStaysForADayAndWhatComesIsReplaced() = runAiringTest {
        store(libraryEntry(mediaId = 1))
        store(libraryEntry(mediaId = 2))
        val first = episode(1, 5, TestStart)
        val moved = episode(1, 6, TestStart + 2.days)
        val cancelled = episode(2, 3, TestStart + 3.days)
        answer(first, moved, cancelled)
        step.run(background)

        // A day later the first one is exactly a day old. The second was postponed, and the third is off.
        advance(1.days)
        val postponed = moved.copy(airingAt = TestStart + 4.days)
        answer(postponed)
        step.run(background)
        assertEquals(setOf(first, postponed), stored())

        advance(1.seconds)
        answer(postponed)
        step.run(background)
        assertEquals(setOf(postponed), stored())
    }

    @Test
    fun aFailureLeavesTheScheduleAsItWas() = runAiringTest {
        store(libraryEntry(mediaId = 1))
        val episode = episode(1, 5, TestStart + 1.hours)
        answer(episode)
        step.run(background)
        advance(3.days)

        answer(episode(1, 6, TestStart + 4.days), hasNext = true)
        remote.enqueueAiring(Result.failure(AppError.Network()))
        assertEquals(TemporaryFailure(Reason.Offline), step.run(background))
        assertEquals(setOf(episode), stored())

        remote.enqueueAiring(Result.failure(ScriptedLibraryRemoteDataSource.RejectedEdit))
        assertEquals(SyncOutcome.Rejected(ScriptedLibraryRemoteDataSource.RejectedEdit), step.run(background))
        assertEquals(setOf(episode), stored())
    }

    @Test
    fun aTitleNoLongerFollowedKeepsWhatItAiredToday() = runAiringTest {
        store(libraryEntry(mediaId = 1))
        store(libraryEntry(mediaId = 2))
        val aired = episode(1, 5, TestStart - 1.hours)
        answer(aired, episode(1, 6, TestStart + 6.days), episode(2, 3, TestStart - 1.hours))
        step.run(background)

        // The first is paused. The episode of the second didn't air after all.
        store(libraryEntry(mediaId = 1).edited { copy(status = MediaListStatus.PAUSED) })
        answer()
        step.run(background)

        assertEquals(setOf(aired), stored())
    }

    @Test
    fun anUndoneRemovalStillHasItsEpisodes() = runAiringTest {
        store(libraryEntry(mediaId = 1))
        val aired = episode(1, 5, TestStart - 1.hours)
        answer(aired)
        step.run(background)

        actions.remove(1, undoable = true)
        actions.undoRemove(1)

        assertEquals(setOf(aired), stored())
    }

    @Test
    fun nothingIsStoredForAViewerWhoLoggedOut() = runAiringTest {
        store(libraryEntry(mediaId = 1))
        remote.answersAfter = 1.minutes
        answer(episode(1, 5, TestStart))

        var outcome: SyncOutcome? = null
        val running = scope.launch { outcome = step.run(background) }
        scope.runCurrent()
        database.sessionDataDao().wipe()
        running.join()

        assertIs<SyncOutcome.Rejected>(outcome)
        assertEquals(emptySet(), stored())
    }

    private class AiringTest(
        val scope: TestScope,
        val step: AiringSyncStep,
        val remote: ScriptedLibraryRemoteDataSource,
        val database: AppDatabase,
        val actions: LibraryEntryActionsImpl,
        private val library: LibraryStore,
    ) {
        suspend fun store(entry: RemoteLibraryEntry) =
            library.write(viewerId = 7, listOf(entry), sync = null).getOrThrow()

        fun answer(vararg episodes: AiringScheduleEntity, hasNext: Boolean = false) =
            remote.enqueueAiring(Result.success(AiringPage(episodes.toList(), hasNext)))

        suspend fun stored(): Set<AiringScheduleEntity> = database.airingScheduleDao().episodes().first().toSet()

        fun advance(by: Duration) = scope.advanceTimeBy(by)
    }

    private fun episode(mediaId: Int, episode: Int, airingAt: Instant) =
        AiringScheduleEntity(mediaId, episode, airingAt)

    private fun runAiringTest(test: suspend AiringTest.() -> Unit): TestResult = runStepTest {
        val clock = scope.testClock()
        val step = AiringSyncStep(remote, database, clock, TestTimeZoneProvider)
        AiringTest(scope, step, remote, database, actions, LibraryStore(database, UndoableRemovals())).test()
    }
}
