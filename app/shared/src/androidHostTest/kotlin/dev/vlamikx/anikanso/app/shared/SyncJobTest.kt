// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Context
import android.os.Build
import androidx.work.Configuration
import androidx.work.ListenableWorker.Result
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The 6-hour job in WorkManager and what a run of it answers (ADR-0072), through the real [SyncRunner]. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.S]) // The app's minSdk.
class SyncJobTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val session = FakeSession(SessionState.LoggedIn(7))
    private val step = FakeStep()
    private val job = SyncJob(context, buildInfo(offlineSample = false))
    private val dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher())
    private val runner = SyncRunner(
        setOf(step),
        session,
        TestScope().testClock(),
        dispatchers,
    )
    private val factory = GraphWorkerFactory(
        mapOf(
            SyncWorker::class to
                SyncWorker.Factory { context, parameters -> SyncWorker(context, parameters, runner, session, job) },
        ),
    )

    @Test
    fun `each outcome of the Sync has its answer to WorkManager`() = runTest {
        startWorkManager()
        val answers = mapOf(
            SyncOutcome.Done to Result.success(),
            SyncOutcome.Rejected(AppError.NotFound()) to Result.success(),
            SyncOutcome.TokenRefused to Result.success(),
            TemporaryFailure(Reason.Offline) to Result.retry(),
            TemporaryFailure(Reason.NotAnswering) to Result.retry(),
        )
        for ((outcome, answer) in answers) {
            step.answer = outcome

            assertEquals(answer, worker().doWork(), "$outcome")
        }
        assertEquals(List(answers.size) { false }, step.contexts.map { it.full || it.startedByPerson })
    }

    @Test
    fun `a run on a lapsed Session sends nothing and leaves the job`() = runTest {
        startWorkManager()
        job.start()
        session.state.value = SessionState.Lapsed(7)

        assertEquals(Result.success(), worker().doWork())

        assertEquals(emptyList(), step.contexts)
        assertEquals(WorkInfo.State.ENQUEUED, work()?.state)
    }

    @Test
    fun `a run that finds a Guest cancels the job`() {
        startWorkManager()
        job.start()
        session.state.value = SessionState.Guest

        runNow()

        assertEquals(emptyList(), step.contexts)
        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
    }

    @Test
    fun `a run that failed for now is tried again, after the throttle's first pause`() {
        startWorkManager()
        job.start()
        val scheduledAt = assertNotNull(work()).nextScheduleTimeMillis - TimeUnit.HOURS.toMillis(6)
        step.answer = TemporaryFailure(Reason.Offline)

        runNow()

        assertEquals(1, step.contexts.size)
        val work = assertNotNull(work())
        assertEquals(WorkInfo.State.ENQUEUED to 1, work.state to work.runAttemptCount)
        val wait = TimeUnit.MILLISECONDS.toMinutes(work.nextScheduleTimeMillis - scheduledAt)
        assertTrue(wait in 5L..6L, "$wait minutes")
    }

    @Test
    fun `the job runs every 6 hours once a network is connected`() {
        startWorkManager()
        job.start()
        val id = assertNotNull(work()).let {
            assertEquals(NetworkType.CONNECTED, it.constraints.requiredNetworkType)
            assertEquals(TimeUnit.HOURS.toMillis(6), it.periodicityInfo?.repeatIntervalMillis)
            assertEquals(TimeUnit.HOURS.toMillis(6), it.initialDelayMillis)
            it.id
        }
        val driver = assertNotNull(WorkManagerTestInitHelper.getTestDriver(context))

        driver.setAllConstraintsMet(id)
        assertEquals(0, step.contexts.size, "the login or the start already brings a Sync")
        driver.setInitialDelayMet(id)
        assertEquals(1, step.contexts.size)

        driver.setPeriodDelayMet(id)
        assertEquals(1, step.contexts.size, "no network")
        driver.setAllConstraintsMet(id)
        assertEquals(2, step.contexts.size)
        assertEquals(WorkInfo.State.ENQUEUED, work()?.state)
    }

    @Test
    fun `starting it again keeps the one that is there, and stopping cancels it`() {
        startWorkManager()
        job.start()
        val first = assertNotNull(work()).id

        job.start()
        assertEquals(first, work()?.id)

        job.stop()
        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
        job.start()
        assertEquals(WorkInfo.State.ENQUEUED, work()?.state)
    }

    @Test
    fun `the Offline sample schedules nothing, and cancels what a live build left`() {
        startWorkManager()
        val sampleJob = SyncJob(context, buildInfo(offlineSample = true))

        sampleJob.start()
        assertNull(work())

        job.start()
        sampleJob.start()
        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
    }

    @Test
    fun `the app's graph has the job and makes its worker`() {
        val graph = createAppGraph(
            context,
            offlineSample = true,
            aniListClientId = "1",
            versionName = "0.1.0",
            versionCode = 1000,
        )
        val made = TestListenableWorkerBuilder<SyncWorker>(context)
            .setWorkerFactory(graph.workConfiguration.workerFactory)
            .build()

        assertIs<SyncWorker>(made)
        assertEquals(1, graph.backgroundJobs.count { it is SyncJob })
    }

    private fun startWorkManager() = WorkManagerTestInitHelper.initializeTestWorkManager(
        context,
        Configuration.Builder().setWorkerFactory(factory).setExecutor(SynchronousExecutor()).build(),
    )

    /** Lets the scheduled job run. */
    private fun runNow() {
        val driver = assertNotNull(WorkManagerTestInitHelper.getTestDriver(context))
        val id = assertNotNull(work()).id
        driver.setAllConstraintsMet(id)
        driver.setInitialDelayMet(id)
    }

    private fun worker(): SyncWorker =
        TestListenableWorkerBuilder<SyncWorker>(context).setWorkerFactory(factory).build()

    /** The unique work, or null when none was ever enqueued. */
    private fun work(): WorkInfo? =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(SYNC_WORK).get().singleOrNull()

    private fun buildInfo(offlineSample: Boolean) =
        BuildInfo(
            debug = true,
            offlineSample = offlineSample,
            aniListClientId = "1",
            versionName = "0.1.0",
            versionCode = 1000,
        )

    private class FakeStep : SyncStep {
        override val order = 10
        var answer: SyncOutcome = SyncOutcome.Done
        val contexts = mutableListOf<SyncContext>()

        override suspend fun run(context: SyncContext): SyncOutcome {
            contexts += context
            return answer
        }
    }
}
