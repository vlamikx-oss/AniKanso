// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** +1 on a real database. The rules themselves are tested in `domain`. */
class LibraryEntryActionsImplTest {

    @Test
    fun fiveQuickOnesAllCountInOnePendingEdit() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))

        val results = coroutineScope { List(5) { async { actions.incrementProgress(1) } }.awaitAll() }

        assertEquals(List(5) { IncrementResult.Progressed }, results)
        assertEquals(8, storedEntry(1).progress)
        val edit = database.libraryEditWriteDao().pending().single()
        assertEquals(Triple(PendingField.PROGRESS, "3", "8"), Triple(edit.field, edit.base, edit.value))
    }

    @Test
    fun theLastEpisodeSaysWhetherTheEntryIsScored() = runStepTest {
        val nearlyDone = libraryEntry(mediaId = 1).edited { copy(progress = 11) }
        val unscored = libraryEntry(mediaId = 2).edited { copy(progress = 11, scoreRaw = 0) }
        fetchAll(nearlyDone, unscored)

        assertEquals(IncrementResult.Completed(scored = true), actions.incrementProgress(1))
        assertEquals(IncrementResult.Completed(scored = false), actions.incrementProgress(2))

        val completed = storedEntry(1)
        assertEquals(MediaListStatus.COMPLETED, completed.status)
        // The day in the Viewer's time zone.
        assertEquals(
            listOf<Int?>(2026, 1, 16),
            with(completed) { listOf(completedYear, completedMonth, completedDay) },
        )
        assertEquals(listOf<Int?>(2026, 1, null), with(completed) { listOf(startedYear, startedMonth, startedDay) })
    }

    @Test
    fun nothingChangesWithoutAnEntryOrPastTheLastAiredEpisode() = runStepTest {
        val caughtUp = libraryEntry(mediaId = 1).let {
            it.copy(media = it.media.copy(nextAiringEpisode = AiringEpisode(4, TestStart + 1.hours)))
        }
        fetchAll(caughtUp)

        assertEquals(IncrementResult.Unchanged, actions.incrementProgress(1))
        assertEquals(IncrementResult.Unchanged, actions.incrementProgress(2))
        database.sessionDataDao().wipe()
        assertEquals(IncrementResult.Unchanged, actions.incrementProgress(1))

        assertEquals(emptyList(), database.libraryEditWriteDao().pending())
    }

    @Test
    fun theOutboxCountsEntriesFromTheOldestEdit() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1), libraryEntry(mediaId = 2))

        LibraryOutboxImpl(database).pending.test {
            assertNull(awaitItem())

            actions.incrementProgress(1)
            assertEquals(PendingEdits(count = 1, oldestEditedAt = TestStart), awaitItem())

            delay(1.minutes)
            actions.incrementProgress(2)
            assertEquals(PendingEdits(count = 2, oldestEditedAt = TestStart), awaitItem())
        }
    }
}
