// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Context
import android.os.Build
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ListenableWorker.Result
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.model.LibraryEpisode
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.notifications.domain.AiringNotifier
import dev.vlamikx.anikanso.feature.notifications.domain.AiringSwitch
import dev.vlamikx.anikanso.feature.notifications.domain.LibraryEpisodes
import dev.vlamikx.anikanso.feature.notifications.domain.NextAiringNotificationUseCase
import dev.vlamikx.anikanso.feature.notifications.domain.NotificationsRepository
import dev.vlamikx.anikanso.feature.notifications.domain.PostAiringNotificationsUseCase
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.UUID
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** The job in WorkManager that waits for the next episode, and what a run of it does (ADR-0075). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.S]) // The app's minSdk.
class AiringJobTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val session = FakeSession(SessionState.LoggedIn(7))
    private val device = Device()
    private val dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher())
    private val runs =
        AiringRuns(PostAiringNotificationsUseCase(device, device, device, device, device), session, dispatchers)
    private val job = job(offlineSample = false)
    private val factory = GraphWorkerFactory(
        mapOf(
            AiringWorker::class to
                AiringWorker.Factory { context, parameters -> AiringWorker(context, parameters, runs, session, job) },
        ),
    )

    @BeforeTest
    fun startWorkManager() = WorkManagerTestInitHelper.initializeTestWorkManager(
        context,
        Configuration.Builder().setWorkerFactory(factory).setExecutor(SynchronousExecutor()).build(),
    )

    @Test
    fun `it waits for the next episode, and for nothing else`() {
        device.stored.value = listOf(episode(5, after = 2.hours), episode(6, after = 9.hours))

        job.start()

        val work = assertNotNull(work())
        assertEquals(WorkInfo.State.ENQUEUED, work.state)
        // A moment after it, because a run before the episode airs would find nothing.
        assertEquals(2.hours + 1.milliseconds, work.initialDelayMillis.milliseconds)
        assertEquals(Constraints.NONE, work.constraints)
    }

    @Test
    fun `a change of the episodes replaces it, and with none to wait for it goes`() {
        job.start()
        assertNull(work())

        device.stored.value = listOf(episode(5, after = 2.hours))
        val first = assertNotNull(work())
        device.stored.value = listOf(episode(5, after = 1.hours))
        val second = assertNotNull(work())

        assertNotEquals(first.id, second.id)
        assertEquals(1.hours + 1.milliseconds, second.initialDelayMillis.milliseconds)
        device.stored.value = listOf(episode(5, after = 1.hours, progress = 5))
        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
    }

    @Test
    fun `it posts once the episode has aired, and is set for the next one`() {
        device.stored.value = listOf(episode(5, after = 2.hours), episode(6, after = 9.hours))
        job.start()
        val first = assertNotNull(work()).id

        device.time += 2.hours
        runNow(first)

        assertEquals(listOf(5), device.posted)
        val next = assertNotNull(work())
        assertNotEquals(first, next.id)
        assertEquals(WorkInfo.State.ENQUEUED, next.state)
        assertEquals(7.hours + 1.milliseconds, next.initialDelayMillis.milliseconds)

        device.time += 7.hours
        runNow(next.id)
        assertEquals(listOf(5, 6), device.posted)
    }

    /** The process may end before anything else in the app sees that the run is over. */
    @Test
    fun `a run sets the job for the next one by itself`() = runTest {
        device.stored.value = listOf(episode(5, after = 2.hours), episode(6, after = 9.hours))
        device.time += 2.hours

        assertEquals(Result.success(), worker().doWork())

        assertEquals(listOf(5), device.posted)
        assertEquals(7.hours + 1.milliseconds, work()?.initialDelayMillis?.milliseconds)
    }

    @Test
    fun `a Sync that posts sets it again`() = runTest {
        device.stored.value = listOf(episode(5, after = 2.hours))
        job.start()
        val first = assertNotNull(work()).id
        device.time += 1.hours

        PostAiringNotificationsUseCase(device, device, device, device, device)()

        val work = assertNotNull(work())
        assertNotEquals(first, work.id)
        assertEquals(1.hours + 1.milliseconds, work.initialDelayMillis.milliseconds)
    }

    @Test
    fun `a start posts what the job missed`() {
        device.stored.value = listOf(episode(5, after = 2.hours), episode(6, after = 9.hours))
        device.time += 3.hours

        job.start()

        assertEquals(listOf(5), device.posted)
        assertEquals(6.hours + 1.milliseconds, work()?.initialDelayMillis?.milliseconds)
    }

    @Test
    fun `switching them off cancels it, and switching them on sets it again`() {
        device.stored.value = listOf(episode(5, after = 2.hours), episode(6, after = 9.hours))
        job.start()

        device.switch.value = false
        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
        device.time += 3.hours
        device.switch.value = true

        assertEquals(WorkInfo.State.ENQUEUED, work()?.state)
        assertEquals(6.hours + 1.milliseconds, work()?.initialDelayMillis?.milliseconds)
        assertEquals(emptyList(), device.posted, "no backlog")
    }

    @Test
    fun `it stops with the Session`() {
        device.stored.value = listOf(episode(5, after = 2.hours))
        job.start()

        job.stop()
        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
        device.stored.value = listOf(episode(5, after = 1.hours))

        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
    }

    @Test
    fun `a run that finds a Guest posts nothing and leaves no job`() = runTest {
        device.stored.value = listOf(episode(5, after = 2.hours), episode(6, after = 9.hours))
        job.start()
        device.time += 2.hours
        session.state.value = SessionState.Guest

        assertEquals(Result.success(), worker().doWork())

        assertEquals(emptyList(), device.posted)
        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
    }

    @Test
    fun `a run on a lapsed Session posts nothing, and the next login sets the job`() {
        device.stored.value = listOf(episode(5, after = 2.hours), episode(6, after = 9.hours))
        job.start()
        device.time += 2.hours
        session.state.value = SessionState.Lapsed(7)
        runNow(assertNotNull(work()).id)
        assertEquals(WorkInfo.State.SUCCEEDED, work()?.state)
        assertEquals(emptyList(), device.posted)

        // As a login does.
        device.mark.value = device.now()
        session.state.value = SessionState.LoggedIn(7)
        job.start()

        assertEquals(WorkInfo.State.ENQUEUED, work()?.state)
    }

    /** Ended halfway, it would post the episode and then post it again. */
    @Test
    fun `a run goes on when its job is cancelled or the episodes change`() {
        device.stored.value = listOf(episode(5, after = 2.hours))
        job.start()
        device.time += 2.hours
        device.shows = Job()
        val first = assertNotNull(work()).id
        runNow(first)

        device.stored.value = listOf(episode(5, after = 2.hours), episode(6, after = 9.hours))
        assertEquals(first to WorkInfo.State.RUNNING, work()?.run { id to state })
        WorkManager.getInstance(context).cancelWorkById(first)
        device.shows.complete()

        assertEquals(listOf(5), device.posted)
        assertEquals(7.hours + 1.milliseconds, work()?.initialDelayMillis?.milliseconds)
    }

    @Test
    fun `a logout ends a run before it posts`() = runTest {
        device.stored.value = listOf(episode(5, after = 2.hours))
        job.start()
        device.time += 2.hours
        device.shows = Job()
        runNow(assertNotNull(work()).id)

        // As a logout does, in this order.
        session.state.value = SessionState.Guest
        runs.cancelRunning()
        job.stop()
        device.shows.complete()

        assertEquals(emptyList(), device.posted)
        assertEquals(TestStart, device.mark.value)
        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
    }

    @Test
    fun `a run that ends after the logout sets no job`() = runTest {
        device.stored.value = listOf(episode(5, after = 2.hours))
        job.start()
        job.stop()

        job.reset()

        assertEquals(WorkInfo.State.CANCELLED, work()?.state)
    }

    @Test
    fun `a run that fails is tried again`() = runTest {
        device.stored.value = listOf(episode(5, after = 2.hours))
        device.time += 2.hours
        device.failure = IOException("The disk is full.")

        assertEquals(Result.retry(), worker().doWork())
    }

    @Test
    fun `when a start can't post what the job missed, the job tries again`() {
        device.stored.value = listOf(episode(5, after = 2.hours))
        device.time += 3.hours
        device.failure = IOException("The disk is full.")

        job.start()

        val work = assertNotNull(work())
        assertEquals(WorkInfo.State.ENQUEUED to 0L, work.state to work.initialDelayMillis)
    }

    @Test
    fun `the Offline sample schedules nothing, and cancels what a live build left`() {
        device.stored.value = listOf(episode(5, after = 2.hours))
        job.start()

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
        val made = TestListenableWorkerBuilder<AiringWorker>(context)
            .setWorkerFactory(graph.workConfiguration.workerFactory)
            .build()

        assertIs<AiringWorker>(made)
        assertEquals(1, graph.backgroundJobs.count { it is AiringJob })
    }

    /** Lets the scheduled job run. */
    private fun runNow(id: UUID) =
        assertNotNull(WorkManagerTestInitHelper.getTestDriver(context)).setInitialDelayMet(id)

    private fun worker(): AiringWorker =
        TestListenableWorkerBuilder<AiringWorker>(context).setWorkerFactory(factory).build()

    /** The unique work, or null when none was ever enqueued. */
    private fun work(): WorkInfo? =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(AIRING_WORK).get().singleOrNull()

    private fun job(offlineSample: Boolean) = AiringJob(
        context,
        BuildInfo(
            debug = true,
            offlineSample = offlineSample,
            aniListClientId = "1",
            versionName = "0.1.0",
            versionCode = 1000,
        ),
        NextAiringNotificationUseCase(device, device, device, device),
        runs,
        device,
        dispatchers,
    )

    /** All that the Airing notifications see of the device, in memory. */
    private class Device :
        LibraryEpisodes,
        AiringSwitch,
        NotificationsRepository,
        AiringNotifier,
        Clock {
        val stored = MutableStateFlow(emptyList<LibraryEpisode>())
        val switch = MutableStateFlow(true)
        val mark = MutableStateFlow<Instant?>(TestStart)
        val posted = mutableListOf<Int>()

        /** How long ago the test started. */
        var time = Duration.ZERO

        /** Until it completes, the system shows nothing. */
        var shows: CompletableJob = Job().apply { complete() }

        /** Thrown when a run moves the mark. */
        var failure: IOException? = null

        override fun now(): Instant = TestStart + time

        override fun stored() = stored

        override fun isOn() = switch

        override fun postedThrough() = mark

        override suspend fun setPostedThrough(time: Instant) {
            failure?.let { throw it }
            mark.value = time
        }

        override suspend fun titleLanguage(): TitleLanguage? = null

        override suspend fun postEpisode(episode: LibraryEpisode, isFinal: Boolean, language: TitleLanguage?) {
            shows.join()
            posted += episode.episode
        }

        override suspend fun postCombined(episodes: List<LibraryEpisode>, language: TitleLanguage?) = Unit
    }

    private fun episode(number: Int, after: Duration, progress: Int = 4) = LibraryEpisode(
        mediaId = 1,
        episode = number,
        airingAt = TestStart + after,
        status = MediaListStatus.CURRENT,
        progress = progress,
        title = MediaTitle(romaji = "Title", english = null, native = null),
        episodes = null,
        cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
        isAdult = false,
    )
}
