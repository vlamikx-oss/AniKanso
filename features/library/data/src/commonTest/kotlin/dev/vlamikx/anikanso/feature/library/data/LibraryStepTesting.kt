// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.network.ServerClock
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A Sync that the app started by itself. */
internal val background =
    SyncContext(viewerId = 7, startedByPerson = false, firstAfterLogin = false, full = false)

/** A Sync that a person asked for. */
internal val person = background.copy(startedByPerson = true, full = true)

/** What changes the stored entries. */
internal class Editing(
    val pendingEdits: PendingEditStore,
    val actions: LibraryEntryActionsImpl,
    val entries: EntryRepositoryImpl,
)

/** The Library step on a real database that has the Viewer 7, with AniList's answers scripted. */
internal class StepTest(
    val scope: TestScope,
    val step: LibrarySyncStep,
    val remote: ScriptedLibraryRemoteDataSource,
    val database: AppDatabase,
    private val editing: Editing,
    val outbox: LibraryOutboxImpl,
) {
    val serverClock: FakeServerClock get() = remote.serverClock
    val pendingEdits get() = editing.pendingEdits
    val actions get() = editing.actions
    val entries get() = editing.entries

    fun answerChunk(vararg entries: RemoteLibraryEntry, hasNext: Boolean = false) =
        remote.enqueueChunk(Result.success(LibraryChunk(entries.toList(), hasNext)))

    fun answerPage(vararg entries: RemoteLibraryEntry, hasNext: Boolean = false) =
        remote.enqueuePage(Result.success(LibraryPage(entries.toList(), hasNext)))

    suspend fun storedEntry(mediaId: Int): LibraryEntryEntity =
        checkNotNull(database.libraryEditWriteDao().entry(mediaId)) { "$mediaId isn't stored." }.entry

    /** AniList has these entries when the Outbox looks. */
    fun answerEntriesOf(vararg entries: RemoteLibraryEntry) = remote.enqueueEntriesOf(
        Result.success(FoundEntries(entries.toList(), entries.map { it.entry.mediaId }.toSet())),
    )

    /** The base and the value of each pending field. */
    suspend fun pendingEdit(mediaId: Int): Map<PendingField, Pair<String?, String>> =
        database.libraryEditWriteDao().pending(mediaId).associate { it.field to (it.base to it.value) }

    /** Edits the entry, as the edit sheet does. */
    suspend fun edit(mediaId: Int, change: LibraryEntryEntity.() -> LibraryEntryEntity) {
        val lists = database.libraryEditWriteDao().customLists(mediaId).toSet()
        pendingEdits.save(EditableEntry(storedEntry(mediaId).change(), lists))
    }

    /** Adds an entry that AniList doesn't have. */
    suspend fun add(mediaId: Int, status: MediaListStatus = MediaListStatus.PLANNING) {
        val media = libraryEntry(mediaId).media
        database.catalogueDao().upsert(media = listOf(media))
        pendingEdits.add(newEntry(mediaId, status), media)
    }

    /** What [block] gives, with the Outbox's events meanwhile. */
    suspend fun <T> eventsOf(block: suspend () -> T): Pair<T, List<OutboxEvent>> = coroutineScope {
        val events = mutableListOf<OutboxEvent>()
        val collecting = launch(start = CoroutineStart.UNDISPATCHED) { outbox.events.toList(events) }
        val result = block()
        delay(1.seconds)
        collecting.cancel()
        result to events
    }

    /** Runs a Sync that finds these anime and no manga. */
    suspend fun fetchAll(vararg anime: RemoteLibraryEntry) {
        answerChunk(*anime)
        answerChunk()
        assertEquals(SyncOutcome.Done, step.run(background.copy(firstAfterLogin = true, full = true)))
    }
}

internal fun runStepTest(test: suspend StepTest.() -> Unit): TestResult = runTest {
    val clock = testClock()
    val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
    val database = inMemoryAppDatabase(dispatchers)
    val remote = ScriptedLibraryRemoteDataSource(clock)
    val removals = UndoableRemovals()
    val store = LibraryStore(database, removals)
    val step = LibrarySyncStep(
        LibraryDeltaWalk(remote, store),
        LibraryFullFetch(remote, store, database, clock),
        database,
        clock,
    )
    try {
        database.viewerWriteDao().replace(viewer(id = 7))
        val pendingEdits = PendingEditStore(database, clock)
        val edits = RuledEdits(database, pendingEdits, clock, TestTimeZoneProvider)
        val actions =
            LibraryEntryActionsImpl(database, pendingEdits, edits, removals, clock)
        val entries = EntryRepositoryImpl(database, remote, edits, dispatchers)
        val sent = SentEditStore(database, store, pendingEdits, removals, clock)
        val sender = OutboxSender(remote, sent, remote.serverClock)
        val setAside = SetAsideEdits(database, pendingEdits, clock)
        val outbox =
            LibraryOutboxImpl(database, sender, setAside, removals, pendingEdits, dispatchers)
        StepTest(this, step, remote, database, Editing(pendingEdits, actions, entries), outbox).test()
    } finally {
        database.close()
    }
}

/** AniList's clock, which goes with the device's until a test sets another [offset]. */
internal class FakeServerClock : ServerClock {
    override var offset: Duration? = Duration.ZERO
}

internal suspend fun AppDatabase.storedIds(type: MediaType): Set<Int> =
    libraryDao().entries(type, showAdult = true).first().map { it.entry.mediaId }.toSet()

internal suspend fun AppDatabase.sync(): LibrarySyncEntity? = libraryDao().sync().first()
