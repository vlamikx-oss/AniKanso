// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.lifecycle.Lifecycle
import dev.vlamikx.anikanso.core.common.Connectivity
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Starts the Syncs that nobody asks for (ADR-0071, ADR-0072), and sends the Viewer's edits soon after they are made
 * (ADR-0066). Both fail silently, and the next trigger tries again. [SyncRunner] and the Outbox do nothing unless a
 * Viewer is logged in.
 *
 * What it needs is made off the main thread, so starting it doesn't hold up the first frame. The triggers
 * go on for as long as the scope they start in, which is the process unless a test gives another.
 */
@SingleIn(AppScope::class)
@Inject
class SyncTriggers(
    private val syncRunner: () -> SyncRunner,
    private val connectivity: () -> Connectivity,
    private val outbox: () -> LibraryOutbox,
    private val airingRuns: () -> AiringRuns,
    private val clock: Clock,
    dispatchers: DispatcherProvider,
) {
    private val appScope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /**
     * Syncs at a cold start, on returning to the app, and when the network returns. Sends the edits after each one, on
     * leaving the app, and when the network returns. [process] is the whole app's.
     */
    fun startOnAndroid(process: Lifecycle, scope: CoroutineScope = appScope) {
        val state = process.currentStateFlow
        scope.launch { catchUpWhenTheNetworkReturns() }
        scope.launch { sendAfterEachEdit() }
        scope.launch { sendOnEachLeave(state) }
        scope.launch { syncOnEachReturn(state) }
    }

    /**
     * Syncs at launch, every [DesktopInterval] while the app stays open, and when the network returns. Sends the edits
     * after each one, and when the network returns. Every [DesktopCheckInterval] it posts the Airing notifications that
     * are due.
     */
    fun startOnDesktop(scope: CoroutineScope = appScope) {
        scope.launch { catchUpWhenTheNetworkReturns() }
        scope.launch { sendAfterEachEdit() }
        scope.launch { syncAtLaunchAndRegularly() }
    }

    /** A cold start is the first return: the process may have started earlier, for background work. */
    private suspend fun syncOnEachReturn(process: StateFlow<Lifecycle.State>) {
        process.map { it.isAtLeast(Lifecycle.State.STARTED) }.distinctUntilChanged().collectLatest { inForeground ->
            if (inForeground && sinceLastSync().let { it == null || it > ForegroundInterval }) sync()
        }
    }

    /** Each edit starts the wait again, so that quick ones are sent together. */
    private suspend fun sendAfterEachEdit() {
        outbox().pending.map { it?.lastEditedAt }.distinctUntilChanged().collectLatest { editedAt ->
            if (editedAt == null) return@collectLatest
            delay(SendAfter)
            outbox().flush()
        }
    }

    /** Android may stop the app at any time once nobody sees it. */
    private suspend fun sendOnEachLeave(process: StateFlow<Lifecycle.State>) {
        process.map { it.isAtLeast(Lifecycle.State.STARTED) }.distinctUntilChanged().dropWhile { !it }
            .collectLatest { inForeground -> if (!inForeground) outbox().flush() }
    }

    private suspend fun syncAtLaunchAndRegularly() {
        sync()
        while (true) {
            // Stands still while the computer is suspended, and the clock doesn't. So the time is read at each check.
            delay(DesktopCheckInterval)
            // So does the timer of the Airing notifications, and a Sync without a network wouldn't get to them.
            airingRuns().run()
            if (sinceLastSync().let { it == null || it >= DesktopInterval }) sync()
        }
    }

    private suspend fun catchUpWhenTheNetworkReturns() {
        connectivity().online.dropWhile { it }.collectLatest { online ->
            if (!online) return@collectLatest
            outbox().flush()
            // One that still runs may be about to fail, because it began without a network.
            val last = syncRunner().status.first { !it.running }.lastOutcome
            if (last is SyncOutcome.TemporaryFailure) sync()
        }
    }

    /** How long ago the last Sync finished. Null when none has since the app started. */
    private fun sinceLastSync(): Duration? = syncRunner().status.value.lastFinishedAt?.let { clock.now() - it }

    private suspend fun sync() {
        syncRunner().sync(SyncTrigger.Automatic)
    }
}

private val SendAfter = 3.seconds
private val ForegroundInterval = 15.minutes
private val DesktopCheckInterval = 15.minutes
private val DesktopInterval = 6.hours
