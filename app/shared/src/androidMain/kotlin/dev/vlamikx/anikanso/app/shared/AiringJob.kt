// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.notifications.domain.NextAiringNotificationUseCase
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import kotlin.time.Clock

/** The name of the unique work. It is stored on the device, so changing it leaves the old job running. */
internal const val AIRING_WORK = "airing"

/**
 * Posts each Airing notification once its episode airs, though the app was closed meanwhile (ADR-0075). The job waits for
 * the next episode alone, and is set again when that changes and after each run. It asks nobody but the device, so it
 * needs no network. The Offline sample has no such job, because it posts nothing.
 */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class)
@ExposeImplBinding
@Inject
class AiringJob(
    private val context: Context,
    private val buildInfo: BuildInfo,
    private val nextAiringNotification: NextAiringNotificationUseCase,
    private val runs: AiringRuns,
    private val clock: Clock,
    dispatchers: DispatcherProvider,
) : BackgroundJob {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /** Follows what comes next. */
    private var following: Job? = null

    /** Keeps a run that a logout overtakes from setting the job again. */
    @Volatile
    private var stopped = false

    /** Lets the last one to set the job be the one that read last. */
    private val mutex = Mutex()

    override fun start() {
        if (buildInfo.offlineSample) return stop()
        stopped = false
        following?.cancel()
        following = scope.launch {
            nextAiringNotification().collect { airingAt ->
                // What is due already posts here, and then the next time comes. Should it fail, the job tries again.
                val isDue = airingAt != null && airingAt <= clock.now()
                if (!isDue || !runs.run()) reset()
            }
        }
    }

    override fun stop() {
        stopped = true
        following?.cancel()
        WorkManager.getInstance(context).cancelUniqueWork(AIRING_WORK)
    }

    /** Sets the job for the next episode, in place of the one there is. Returns once that is stored. */
    internal suspend fun reset() = mutex.withLock {
        val airingAt = nextAiringNotification().first()
        val works = WorkManager.getInstance(context)
        if (airingAt == null || stopped) {
            works.cancelUniqueWork(AIRING_WORK).await()
            return@withLock
        }
        // WorkManager counts in whole milliseconds, and a run just before the episode airs would find nothing.
        val wait = (airingAt - clock.now()).inWholeMilliseconds + 1
        val request = OneTimeWorkRequestBuilder<AiringWorker>()
            .setInitialDelay(wait.coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, FIRST_RETRY_MINUTES, TimeUnit.MINUTES)
            .build()
        works.enqueueUniqueWork(AIRING_WORK, ExistingWorkPolicy.REPLACE, request).await()
    }
}

/**
 * One run of [AiringJob]. It sets the job for the episode after it before it ends, because Android may stop the app right
 * then.
 */
@AssistedInject
class AiringWorker(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val runs: AiringRuns,
    private val session: Session,
    private val job: AiringJob,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = when (session.awaitState()) {
        is SessionState.LoggedIn -> if (runs.run()) {
            // This replaces the work that runs here, which has nothing left to do.
            job.reset()
            Result.success()
        } else {
            Result.retry()
        }

        // The next login starts anew.
        is SessionState.Lapsed -> Result.success()

        // A logout cancels the job, unless the app died halfway through it.
        SessionState.Guest -> {
            job.stop()
            Result.success()
        }
    }

    @AssistedFactory
    @ContributesIntoMap(AppScope::class)
    @WorkerKey(AiringWorker::class)
    fun interface Factory : WorkerCreator {
        override fun create(context: Context, parameters: WorkerParameters): AiringWorker
    }
}
