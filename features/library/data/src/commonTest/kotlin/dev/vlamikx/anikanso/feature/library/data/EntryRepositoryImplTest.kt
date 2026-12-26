// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Call
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** One title for the edit sheet, on a real database. */
class EntryRepositoryImplTest {

    @Test
    fun aTitleTheDeviceDoesNotKnowIsLoadedOnceAskedFor() = runStepTest {
        val card = libraryEntry(mediaId = 1).media
        remote.enqueueMedia(Result.failure(AppError.Network()))
        remote.enqueueMedia(Result.success(card))

        assertNull(entries.title(1).first())
        assertIs<AppError.Network>(entries.load(1).exceptionOrNull())
        assertNull(entries.title(1).first())

        assertEquals(Result.success(Unit), entries.load(1))
        val title = assertNotNull(entries.title(1).first())
        assertEquals(card to null, title.media to title.entry)
        assertEquals(TitleLanguage.ROMAJI, title.titleLanguage)
        assertEquals(listOf(Lane.Now, Lane.Now), remote.calls.filterIsInstance<Call.Media>().map { it.lane })
    }

    @Test
    fun anAdultTitleIsHiddenWhileThoseAreOff() = runStepTest {
        val adult = libraryEntry(mediaId = 1).media.copy(isAdult = true)
        database.catalogueDao().upsert(media = listOf(adult))

        assertEquals(true, entries.title(1).first()?.hidden)
        database.viewerWriteDao().replace(viewer(id = 7).copy(displayAdultContent = true))
        assertEquals(false, entries.title(1).first()?.hidden)
        database.sessionDataDao().wipe()
        database.catalogueDao().upsert(media = listOf(adult))
        assertEquals(true, entries.title(1).first()?.hidden)
    }

    @Test
    fun aPickIsStoredAndTheNextTakesItsPlace() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))

        entries.title(1).test {
            assertEquals(MediaListStatus.CURRENT, awaitItem()?.entry?.status)

            val completed = entries.pickStatus(1, MediaListStatus.COMPLETED, last = null)
            assertEquals(completed?.after, awaitItem()?.entry)
            assertEquals(12, completed?.after?.progress)

            entries.pickStatus(1, MediaListStatus.CURRENT, last = completed)
            assertEquals(completed?.before, awaitItem()?.entry)
        }
        assertEquals(emptyMap(), pendingEdit(1))
    }

    @Test
    fun pickingForATitleThatWasRemovedChangesNothing() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))
        actions.remove(1)

        assertNull(entries.pickStatus(1, MediaListStatus.PAUSED, last = null))
        assertNull(entries.title(1).first()?.entry)
    }
}
