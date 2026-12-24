// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.ExposeImplBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** The name of the unique work. It is stored on the device, so changing it leaves the old job running. */
internal const val OUTBOX_WORK = "outbox"

private const val DELAY_MINUTES = 1L

/**
 * Sends the Viewer's edits once a network is connected, though the app was closed meanwhile (ADR-0066, ADR-0072). Each
 * edit schedules it, unless it is scheduled already. The Offline sample has no such job, because its data ends with the
 * app.
 */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class)
@ExposeImplBinding
@Inject
class OutboxJob(
    private val context: Context,
    private val buildInfo: BuildInfo,
    private val outbox: () -> LibraryOutbox,
    dispatchers: DispatcherProvider,
) : BackgroundJob {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /** Follows the edits. */
    private var following: Job? = null

    override fun start() {
        if (buildInfo.offlineSample) return stop()
        // Again at a new login, which finds what waited through a lapsed Session.
        following?.cancel()
        following = scope.launch {
            outbox().pending.map { it?.lastEditedAt }.distinctUntilChanged().filterNotNull().collect { schedule() }
        }
    }

    override fun stop() {
        following?.cancel()
        WorkManager.getInstance(context).cancelUniqueWork(OUTBOX_WORK)
    }

    private fun schedule() {
        val request = OneTimeWorkRequestBuilder<OutboxWorker>()
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            // The app itself sends an edit 3 seconds after the last one. A job that ran at once would send the first of
            // five quick ones by itself.
            .setInitialDelay(DELAY_MINUTES, TimeUnit.MINUTES)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, FIRST_RETRY_MINUTES, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(OUTBOX_WORK, ExistingWorkPolicy.KEEP, request)
    }
}

/**
 * One run of [OutboxJob], through the same Outbox as every other trigger. It finds nothing to send when the app already
 * did. Only a temporary failure is worth trying again: a new login or the next Sync sends what is left otherwise.
 */
@AssistedInject
class OutboxWorker(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val outbox: LibraryOutbox,
    private val session: Session,
    private val job: OutboxJob,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = when (session.awaitState()) {
        is SessionState.LoggedIn -> when (outbox.flush()) {
            FlushOutcome.Offline, FlushOutcome.NotAnswering -> Result.retry()
            FlushOutcome.Done, FlushOutcome.SomeLeft, FlushOutcome.NotLoggedIn -> Result.success()
        }

        is SessionState.Lapsed -> Result.success()

        // A logout cancels the job, unless the app died halfway through it.
        SessionState.Guest -> {
            job.stop()
            Result.success()
        }
    }

    @AssistedFactory
    @ContributesIntoMap(AppScope::class)
    @WorkerKey(OutboxWorker::class)
    fun interface Factory : WorkerCreator {
        override fun create(context: Context, parameters: WorkerParameters): OutboxWorker
    }
}
