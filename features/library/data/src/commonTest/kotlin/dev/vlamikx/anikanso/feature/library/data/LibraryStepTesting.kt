// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.assertEquals

/** A Sync that the app started by itself. */
internal val background =
    SyncContext(viewerId = 7, startedByPerson = false, firstAfterLogin = false, full = false)

/** A Sync that a person asked for. */
internal val person = background.copy(startedByPerson = true, full = true)

/** The Library step on a real database that has the Viewer 7, with AniList's answers scripted. */
internal class StepTest(
    val step: LibrarySyncStep,
    val remote: ScriptedLibraryRemoteDataSource,
    val database: AppDatabase,
    val pendingEdits: PendingEditStore,
    val actions: LibraryEntryActionsImpl,
) {
    fun answerChunk(vararg entries: RemoteLibraryEntry, hasNext: Boolean = false) =
        remote.enqueueChunk(Result.success(LibraryChunk(entries.toList(), hasNext)))

    fun answerPage(vararg entries: RemoteLibraryEntry, hasNext: Boolean = false) =
        remote.enqueuePage(Result.success(LibraryPage(entries.toList(), hasNext)))

    suspend fun storedEntry(mediaId: Int): LibraryEntryEntity =
        checkNotNull(database.libraryEntryWriteDao().entry(mediaId)) { "$mediaId isn't stored." }.entry

    /** Runs a Sync that finds these anime and no manga. */
    suspend fun fetchAll(vararg anime: RemoteLibraryEntry) {
        answerChunk(*anime)
        answerChunk()
        assertEquals(SyncOutcome.Done, step.run(background.copy(firstAfterLogin = true, full = true)))
    }
}

internal fun runStepTest(test: suspend StepTest.() -> Unit): TestResult = runTest {
    val clock = testClock()
    val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
    val remote = ScriptedLibraryRemoteDataSource(clock)
    val store = LibraryStore(database)
    val step = LibrarySyncStep(
        LibraryDeltaWalk(remote, store),
        LibraryFullFetch(remote, store, database, clock),
        database,
        clock,
    )
    try {
        database.viewerWriteDao().replace(viewer(id = 7))
        val pendingEdits = PendingEditStore(database, clock)
        val actions = LibraryEntryActionsImpl(database, pendingEdits, clock, TestTimeZoneProvider)
        StepTest(step, remote, database, pendingEdits, actions).test()
    } finally {
        database.close()
    }
}

internal suspend fun AppDatabase.storedIds(type: MediaType): Set<Int> =
    libraryDao().entries(type, showAdult = true).first().map { it.entry.mediaId }.toSet()

internal suspend fun AppDatabase.sync(): LibrarySyncEntity? = libraryDao().sync().first()
