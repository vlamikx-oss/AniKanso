// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The Outbox over the Pending edits in the database. It keeps flushes to one at a time, and [sender] does each. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<LibraryOutbox>())
@ContributesIntoSet(AppScope::class, binding = binding<ViewerWork>())
@Inject
internal class LibraryOutboxImpl(
    database: AppDatabase,
    private val sender: OutboxSender,
    dispatchers: DispatcherProvider,
) : LibraryOutbox,
    ViewerWork {

    override val pending: Flow<PendingEdits?> = database.libraryDao().pendingEdits()
        .map { waiting ->
            val oldest = waiting.oldestEditedAt
            val last = waiting.lastEditedAt
            if (oldest == null || last == null) null else PendingEdits(waiting.count, oldest, last)
        }
        .distinctUntilChanged()

    private val mutableEvents = MutableSharedFlow<OutboxEvent>(
        // Whoever tells the Viewer never holds up a flush.
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val events: Flow<OutboxEvent> = mutableEvents.asSharedFlow()

    /** A flush runs here, not in whoever asked for it: others may wait for it too. */
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /** Guards [running] and all that is in it. */
    private val mutex = Mutex()
    private var running: Flush? = null

    override suspend fun flush(someoneWaits: Boolean): FlushOutcome {
        val lane = if (someoneWaits) Lane.Now else Lane.Later
        val flush = mutex.withLock {
            val current = running
            if (current == null) {
                Flush(lane).also {
                    running = it
                    it.job = scope.launch { run(it, lane) }
                }
            } else {
                current.askedAgain = true
                if (lane == Lane.Now && current.lane == Lane.Later) current.restartInNow()
                current
            }
        }
        return flush.outcome.await()
    }

    /** Ends the running flush, for whoever waits for it as if nobody were logged in. */
    override suspend fun cancelRunning() = mutex.withLock {
        scope.coroutineContext.cancelChildren()
        // The flush may want the mutex too. It is cancelled, so it gives up waiting for it.
        scope.coroutineContext.job.children.forEach { it.join() }
        running?.outcome?.complete(FlushOutcome.NotLoggedIn)
        running = null
    }

    /** Its request may be waiting for a turn that Later doesn't get for long. Sending one twice does no harm. */
    private fun Flush.restartInNow() {
        lane = Lane.Now
        val slow = job
        job = scope.launch {
            slow?.cancelAndJoin()
            run(this@restartInNow, Lane.Now)
        }
    }

    private suspend fun run(flush: Flush, lane: Lane) {
        do {
            val outcome = outcomeOf(lane)
            val ended = mutex.withLock {
                // Whoever asked just now may have edited something after the last look at what waits, or may know that
                // the network is back.
                val again = flush.askedAgain && outcome in WorthAnotherLook
                flush.askedAgain = false
                if (!again) {
                    running = null
                    flush.outcome.complete(outcome)
                }
                !again
            }
        } while (!ended)
    }

    private suspend fun outcomeOf(lane: Lane): FlushOutcome {
        // It stays so when something inside the flush cancels it, such as a timeout. The Outbox has to go on then too.
        var outcome = FlushOutcome.SomeLeft
        coroutineScope {
            launch {
                outcome = runSuspendCatching { sender.send(lane, mutableEvents::emit) }.getOrElse {
                    log.e(it) { "A flush failed" }
                    FlushOutcome.SomeLeft
                }
            }
        }
        return outcome
    }

    /** One flush, for everyone who waits for its [outcome]. */
    private class Flush(var lane: Lane) {
        val outcome = CompletableDeferred<FlushOutcome>()
        var job: Job? = null
        var askedAgain = false
    }
}

/** After these, someone who asked during the flush gets another one. */
private val WorthAnotherLook = setOf(FlushOutcome.Done, FlushOutcome.SomeLeft, FlushOutcome.Offline)

private val log = Logger.withTag("Outbox")
