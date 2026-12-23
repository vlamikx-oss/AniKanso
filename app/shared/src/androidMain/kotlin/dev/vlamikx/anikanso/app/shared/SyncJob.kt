// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.ExposeImplBinding
import dev.zacsweers.metro.Inject
import java.util.concurrent.TimeUnit

/** The name of the unique work. It is stored on the device, so changing it leaves the old job running. */
internal const val SYNC_WORK = "sync"

internal const val SYNC_INTERVAL_HOURS = 6L

private const val FIRST_RETRY_MINUTES = 5L

/**
 * Syncs every 6 hours in the background, with the app closed too, whenever a network is connected (ADR-0072). The
 * Offline sample has no such job, because nothing of its data changes.
 */
@ContributesIntoSet(AppScope::class)
@ExposeImplBinding
@Inject
class SyncJob(private val context: Context, private val buildInfo: BuildInfo) : BackgroundJob {

    override fun start() {
        // A live build of the app may have left its job on the device.
        if (buildInfo.offlineSample) return stop()
        val request = PeriodicWorkRequestBuilder<SyncWorker>(SYNC_INTERVAL_HOURS, TimeUnit.HOURS)
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            // Longer than the throttle's pause after each failure, from 2 to 30 minutes (ADR-0073). A run that comes
            // sooner would only keep the device awake until the pause ends.
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, FIRST_RETRY_MINUTES, TimeUnit.MINUTES)
            // It would run at once otherwise, next to the Sync that the login or the start brings.
            .setInitialDelay(SYNC_INTERVAL_HOURS, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(SYNC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    override fun stop() {
        WorkManager.getInstance(context).cancelUniqueWork(SYNC_WORK)
    }
}

/**
 * One run of [SyncJob], through the same [SyncRunner] as every other trigger. Only a temporary failure is worth
 * trying again before the next one: after a refused token or a rejected step, nothing would come out differently.
 */
@AssistedInject
class SyncWorker(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val syncRunner: SyncRunner,
    private val session: Session,
    private val job: SyncJob,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val outcome = syncRunner.sync(SyncTrigger.Automatic)
        // Nobody logged out, or the job would be gone. The stored Session was lost, such as with its key.
        if (outcome == null && session.awaitState() == SessionState.Guest) job.stop()
        return if (outcome is SyncOutcome.TemporaryFailure) Result.retry() else Result.success()
    }

    @AssistedFactory
    @ContributesIntoMap(AppScope::class)
    @WorkerKey(SyncWorker::class)
    fun interface Factory : WorkerCreator {
        override fun create(context: Context, parameters: WorkerParameters): SyncWorker
    }
}
