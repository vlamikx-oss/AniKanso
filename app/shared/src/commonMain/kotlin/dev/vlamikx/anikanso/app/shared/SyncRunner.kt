// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.Sync
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStatus
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.core.common.cancelChildrenAndJoin
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.common.toSyncOutcome
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.syncFailedMessage
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.ExposeImplBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/** Why a Sync starts. */
enum class SyncTrigger {
    /** The app decided to, and nobody waits for it. It fetches what changed. */
    Automatic,

    /** A Viewer just logged in. It fetches everything. */
    Login,

    /** A person asked for it. It fetches everything. */
    Person,
}

/**
 * Runs every Feature's [SyncStep] in order, one Sync at a time, and only while a Viewer is logged in (ADR-0067,
 * ADR-0072). Every trigger comes here: a screen's through [Sync], and the app's own through [sync].
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<Sync>())
@ContributesIntoSet(AppScope::class, binding = binding<ViewerWork>())
@ExposeImplBinding
@Inject
class SyncRunner(
    steps: Set<SyncStep>,
    private val session: Session,
    private val messages: AppMessages,
    private val clock: Clock,
    dispatchers: DispatcherProvider,
) : Sync,
    ViewerWork {

    private val steps = steps.sortedBy { it.order }

    private val mutableStatus = MutableStateFlow(SyncStatus())
    override val status: StateFlow<SyncStatus> = mutableStatus.asStateFlow()

    /** A Sync runs here, not in whoever started it: others may wait for it too. */
    private val scope = CoroutineScope(dispatchers.default + SupervisorJob())

    /** Guards [running] and [followUp]. */
    private val mutex = Mutex()
    private var running: Booking? = null

    /** The Sync that runs after [running]. */
    private var followUp: Booking? = null

    /** Whose Syncs [status] is about. Only the running Sync touches it. */
    private var lastViewerId: Int? = null

    override suspend fun syncNow(): SyncOutcome? = sync(SyncTrigger.Person)

    /**
     * Syncs for [trigger] and returns how that ended, or null when no Viewer is logged in.
     *
     * During another Sync, an automatic trigger starts nothing and gets that Sync's outcome, because it is fetching
     * already. Any other books one Sync to run after it, which every such trigger shares.
     */
    suspend fun sync(trigger: SyncTrigger): SyncOutcome? {
        val booking = mutex.withLock {
            val current = running
            when {
                current == null -> Booking(trigger).also {
                    running = it
                    scope.launch { runFrom(it) }
                }

                trigger == SyncTrigger.Automatic -> current

                else -> followUp?.also { it.triggers += trigger } ?: Booking(trigger).also { followUp = it }
            }
        }
        return booking.outcome.await()
    }

    /**
     * Ends the running Sync and drops the one booked after it. Whoever waits for them gets null, as when nobody is logged
     * in. The next Viewer's [status] starts anew.
     */
    override suspend fun cancelRunning() = mutex.withLock {
        // The Sync may want the mutex too. It is cancelled, so it gives up waiting for it.
        scope.cancelChildrenAndJoin()
        listOfNotNull(running, followUp).forEach { it.outcome.complete(null) }
        running = null
        followUp = null
        mutableStatus.value = SyncStatus()
    }

    /** Runs [first], then the follow-ups booked meanwhile, until there is none. */
    private suspend fun runFrom(first: Booking) {
        var booking: Booking? = first
        while (booking != null) {
            val outcome = runSteps(booking.triggers)
            val next = mutex.withLock {
                mutableStatus.update { it.after(outcome, running = followUp != null) }
                followUp.also {
                    running = it
                    followUp = null
                }
            }
            if (SyncTrigger.Person in booking.triggers) outcome?.toFailure()?.let(::tell)
            booking.outcome.complete(outcome)
            booking = next
        }
    }

    private suspend fun runSteps(triggers: Set<SyncTrigger>): SyncOutcome? {
        val viewer = session.awaitState() as? SessionState.LoggedIn ?: return null
        // What an earlier Viewer's Syncs came to says nothing about this one's.
        mutableStatus.update {
            if (viewer.viewerId ==
                lastViewerId
            ) {
                it.copy(running = true)
            } else {
                SyncStatus(running = true)
            }
        }
        lastViewerId = viewer.viewerId
        val context = SyncContext(
            viewerId = viewer.viewerId,
            startedByPerson = SyncTrigger.Person in triggers,
            firstAfterLogin = SyncTrigger.Login in triggers,
            full = triggers.any { it != SyncTrigger.Automatic },
        )
        var rejected: SyncOutcome.Rejected? = null
        for (step in steps) {
            val outcome = step.outcome(context)
            // The next step would send nothing of theirs, or something of someone else's.
            when (session.state.value) {
                viewer -> Unit
                is SessionState.Lapsed -> return SyncOutcome.TokenRefused
                else -> return null
            }
            when (outcome) {
                SyncOutcome.Done -> Unit

                is SyncOutcome.Rejected -> {
                    log.w(outcome.cause) { "Step ${step.order} was rejected" }
                    rejected = rejected ?: outcome
                }

                is SyncOutcome.TemporaryFailure, SyncOutcome.TokenRefused -> return outcome
            }
        }
        return rejected ?: SyncOutcome.Done
    }

    /** What the step returns. One that throws is rejected, so it takes neither the app nor the other steps down. */
    private suspend fun SyncStep.outcome(context: SyncContext): SyncOutcome {
        // It stays so when something inside the step cancels it, such as a timeout.
        var outcome: SyncOutcome = SyncOutcome.Rejected(AppError.Unknown())
        coroutineScope {
            launch { outcome = runSuspendCatching { this@outcome.run(context) }.getOrElse { it.toSyncOutcome() } }
        }
        return outcome
    }

    private fun SyncStatus.after(outcome: SyncOutcome?, running: Boolean): SyncStatus = when (outcome) {
        null -> copy(running = running)
        is SyncOutcome.TemporaryFailure -> copy(running = running, lastOutcome = outcome)
        else -> SyncStatus(running, lastOutcome = outcome, lastFinishedAt = clock.now())
    }

    /** Every other Sync fails silently, and the next trigger tries again. */
    private fun tell(failure: LoadFailure) = messages.post(syncFailedMessage(failure) { scope.launch { syncNow() } })

    /** One Sync, running or about to, for everyone who waits for its [outcome]. */
    private class Booking(trigger: SyncTrigger) {
        val triggers = mutableSetOf(trigger)
        val outcome = CompletableDeferred<SyncOutcome?>()
    }
}

/** Why it failed, or null when there is nothing to say: a refused token has the lapsed banner for that. */
private fun SyncOutcome.toFailure(): LoadFailure? = when (this) {
    SyncOutcome.Done, SyncOutcome.TokenRefused -> null

    is SyncOutcome.Rejected -> LoadFailure.Other

    is SyncOutcome.TemporaryFailure -> when (reason) {
        SyncOutcome.TemporaryFailure.Reason.Offline -> LoadFailure.Offline
        SyncOutcome.TemporaryFailure.Reason.NotAnswering -> LoadFailure.NotAnswering
    }
}

private val log = Logger.withTag("Sync")
