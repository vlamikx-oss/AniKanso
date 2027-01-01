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
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** The Outbox's job in WorkManager and what a run of it answers (ADR-0066, ADR-0072). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.S]) // The app's minSdk.
class OutboxJobTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val session = FakeSession(SessionState.LoggedIn(7))
    private val outbox = FakeLibraryOutbox()
    private val dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher())
    private val job = job(offlineSample = false)
    private val factory = GraphWorkerFactory(
        mapOf(
            OutboxWorker::class to OutboxWorker.Factory { context, parameters ->
                OutboxWorker(context, parameters, outbox, session, job)
            },
        ),
    )
    private var edits = 0

    @BeforeTest
    fun startWorkManager() = WorkManagerTestInitHelper.initializeTestWorkManager(
        context,
        Configuration.Builder().setWorkerFactory(factory).setExecutor(SynchronousExecutor()).build(),
    )

    @Test
    fun `an edit schedules the job, and the next ones keep it`() {
        job.start()
        assertNull(work())

        edit()
        val first = assertNotNull(work())
        edit()

        assertEquals(first.id, work()?.id)
        assertEquals(NetworkType.CONNECTED, first.constraints.requiredNetworkType)
        assertEquals(TimeUnit.MINUTES.toMillis(1), first.initialDelayMillis, "the app itself sends quick edits first")
    }

    @Test
    fun `it sends the edits once a network is connected, and the next edit schedules it again`() {
        job.start()
        edit()
        val id = assertNotNull(work()).id
        val driver = assertNotNull(WorkManagerTestInitHelper.getTestDriver(context))

        driver.setInitialDelayMet(id)
        assertEquals(0, outbox.flushes.size, "no network")
        driver.setAllConstraintsMet(id)

        assertEquals(listOf(false), outbox.flushes)
        assertEquals(WorkInfo.State.SUCCEEDED, work()?.state)
        edit()
        assertEquals(WorkInfo.State.ENQUEUED, work()?.state)
    }

    @Test
    fun `an edit from before the app started schedules it too`() {
        edit()

        job.start()

        assertEquals(WorkInfo.State.ENQUEUED, work()?.state)
    }

    @Test
    fun `each outcome of a flush has its answer to WorkManager`() = runTest {
        val answers = mapOf(
            FlushOutcome.Done to Result.success(),
            FlushOutcome.SomeLeft to Result.success(),
            FlushOutcome.NotLoggedIn to Result.success(),
            FlushOutcome.Offline to Result.retry(),
            FlushOutcome.NotAnswering to Result.retry(),
        )
        assertEquals(FlushOutcome.entries.toSet(), answers.keys)
        for ((outcome, answer) in answers) {
            outbox.outcome = outcome

            assertEquals(answer, worker().doWork(), "$outcome")
        }
    }

    @Test
    fun `a run that failed for now is tried again, after the throttle's first pause`() {
        job.start()
        edit()
        val scheduledAt = assertNotNull(work()).nextScheduleTimeMillis - TimeUnit.MINUTES.toMillis(1)
        outbox.outcome = FlushOutcome.Offline

        runNow()

        val work = assertNotNull(work())
        assertEquals(WorkInfo.State.ENQUEUED to 1, work.state to work.runAttemptCount)
        val wait = TimeUnit.MILLISECONDS.toMinutes(work.nextScheduleTimeMillis - scheduledAt)
        assertTrue(wait in 5L..6L, "$wait minutes")
    }

    @Test
    fun `a run on a lapsed Session sends nothing and succeeds`() = runTest {
        session.state.value = SessionState.Lapsed(7)

        assertEquals(Result.success(), worker().doWork())

        assertEquals(emptyList(), outbox.flushes)
    }

    @Test
    fun `a new login schedules what waited through a lapsed Session`() {
        job.start()
        edit()
        session.state.value = SessionState.Lapsed(7)
        runNow()
        assertEquals(WorkInfo.State.SUCCEEDED, work()?.state)

        job.start()

        assertEquals(WorkInfo.State.ENQUEUED, work()?.state)
    }

    @Test
    fun `it stops with the Session`() {
        job.start()
        edit()

        job.stop()
        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
        edit()

        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
    }

    @Test
    fun `a run that finds a Guest stops the job`() = runTest {
        job.start()
        session.state.value = SessionState.Guest

        assertEquals(Result.success(), worker().doWork())
        edit()

        assertEquals(emptyList(), outbox.flushes)
        assertNull(work())
    }

    @Test
    fun `the Offline sample schedules nothing, and cancels what a live build left`() {
        job.start()
        edit()

        job(offlineSample = true).start()

        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
    }

    @Test
    fun `the app's graph has the job and makes its worker`() {
        val graph = createAppGraph(
            testApp(context),
            offlineSample = true,
            aniListClientId = "1",
            versionName = "0.1.0",
            versionCode = 1000,
        )
        val made = TestListenableWorkerBuilder<OutboxWorker>(context)
            .setWorkerFactory(graph.workConfiguration.workerFactory)
            .build()

        assertIs<OutboxWorker>(made)
        assertEquals(1, graph.backgroundJobs.count { it is OutboxJob })
    }

    private fun edit() {
        outbox.pending.value = PendingEdits(count = 1, TestStart, lastEditedAt = TestStart + (++edits).seconds)
    }

    /** Lets the scheduled job run. */
    private fun runNow() {
        val driver = assertNotNull(WorkManagerTestInitHelper.getTestDriver(context))
        val id = assertNotNull(work()).id
        driver.setAllConstraintsMet(id)
        driver.setInitialDelayMet(id)
    }

    private fun worker(): OutboxWorker =
        TestListenableWorkerBuilder<OutboxWorker>(context).setWorkerFactory(factory).build()

    /** The unique work, or null when none was ever enqueued. */
    private fun work(): WorkInfo? =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(OUTBOX_WORK).get().singleOrNull()

    private fun job(offlineSample: Boolean) = OutboxJob(
        context,
        BuildInfo(
            debug = true,
            offlineSample = offlineSample,
            aniListClientId = "1",
            versionName = "0.1.0",
            versionCode = 1000,
        ),
        { outbox },
        dispatchers,
    )
}
