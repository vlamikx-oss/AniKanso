// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.model.LibraryEpisode
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.FakeConnectivity
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import dev.vlamikx.anikanso.feature.notifications.domain.AiringNotifier
import dev.vlamikx.anikanso.feature.notifications.domain.NotificationsRepository
import dev.vlamikx.anikanso.feature.notifications.domain.PostAiringNotificationsUseCase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** When the app syncs by itself (ADR-0071, ADR-0072), through the real [SyncRunner]. Each Sync takes a second. */
class SyncTriggersTest {

    private val offline = TemporaryFailure(Reason.Offline)

    // Android

    @Test
    fun androidSyncsAtAColdStartInTheLaterLane() = triggersTest {
        startOnAndroid()
        delay(1.minutes)
        assertEquals(0, syncs, "the process runs, but no screen does")

        toForeground()
        delay(1.minutes)

        assertEquals(listOf(Automatic), step.contexts)
        assertEquals(Lane.Later, step.contexts.single().lane)
    }

    @Test
    fun androidSyncsOnAReturnOver15MinutesAfterTheLastSyncFinished() = triggersTest {
        startOnAndroid()
        toForeground()
        delay(1.seconds)

        delay(15.minutes - AMoment)
        toBackgroundAndBack()
        assertEquals(1, syncs, "exactly 15 minutes")

        delay(1.seconds)
        toBackgroundAndBack()
        assertEquals(2, syncs, "over 15 minutes")

        delay(1.minutes)
        toBackgroundAndBack()
        assertEquals(2, syncs, "the second one counts too")
    }

    @Test
    fun androidDoesNotSyncWhileTheAppStaysOpen() = triggersTest {
        startOnAndroid()
        toForeground()

        delay(24.hours)

        assertEquals(1, syncs)
    }

    @Test
    fun androidSyncsOnEveryReturnUntilOneHasFinished() = triggersTest {
        step.answers += listOf(offline, offline)
        startOnAndroid()
        toForeground()
        delay(1.minutes)

        repeat(3) { toBackgroundAndBack() }

        assertEquals(3, syncs, "two failed, and the third finished")
    }

    /** Android keeps an app in the background off the network, so a Sync there fails though the network is back. */
    @Test
    fun androidRetriesOnTheNextReturnASyncThatFailedInTheBackground() = triggersTest {
        startOnAndroid()
        toForeground()
        delay(1.minutes)
        connectivity.online.value = false
        step.answers += offline
        runner.syncNow()
        assertEquals(2, syncs)

        toBackgroundAndBack()
        assertEquals(2, syncs, "one finished under 15 minutes ago")
        connectivity.online.value = true
        delay(1.minutes)

        assertEquals(3, syncs)
    }

    // The desktop

    @Test
    fun theDesktopSyncsOnceTheSessionIsReadInTheLaterLane() =
        triggersTest(FakeSession(SessionState.LoggedIn(7), readAfter = 5.seconds)) {
            startOnDesktop()
            delay(4.seconds)
            assertEquals(0, syncs)

            delay(2.seconds)

            assertEquals(listOf(Automatic), step.contexts)
        }

    @Test
    fun theDesktopSyncsWhenACheckFinds6HoursSinceTheLastSync() = triggersTest {
        startOnDesktop()

        // The launch's Sync finished a second in, and so did the checks begin.
        delay(6.hours)
        assertEquals(1, syncs)

        delay(1.seconds)
        delay(1.seconds)
        assertEquals(2, syncs)
    }

    @Test
    fun aPersonsSyncPutsTheDesktopsNextOneOff() = triggersTest {
        startOnDesktop()
        delay(3.hours)
        runner.syncNow()

        delay(5.hours)
        assertEquals(2, syncs)

        delay(1.hours + 15.minutes)
        assertEquals(3, syncs)
    }

    @Test
    fun aSuspendOver6HoursSyncsAtTheNextCheck() = triggersTest {
        startOnDesktop()
        delay(20.minutes)

        // The computer's clock goes on, and the app's timers don't.
        clock.suspended += 7.hours
        delay(9.minutes)
        assertEquals(1, syncs)

        delay(2.minutes)
        assertEquals(2, syncs)
    }

    @Test
    fun theDesktopTriesAFailedLaunchAgainAtTheNextCheck() = triggersTest {
        step.answers += TemporaryFailure(Reason.NotAnswering)
        startOnDesktop()

        delay(14.minutes)
        assertEquals(1, syncs)

        delay(2.minutes)
        assertEquals(2, syncs)
    }

    @Test
    fun theDesktopPostsWhatAiredAtEachCheckThoughNoSyncIsDue() = triggersTest {
        startOnDesktop()
        delay(40.minutes)
        assertEquals(listOf(15, 30).map { TestStart + it.minutes + 1.seconds }, airingRunsAt)

        clock.suspended += 2.hours
        delay(10.minutes)

        assertEquals(TestStart + 2.hours + 45.minutes + 1.seconds, airingRunsAt.last())
        assertEquals(1, syncs)
    }

    @Test
    fun androidLeavesThatToItsJob() = triggersTest {
        startOnAndroid()
        toForeground()

        delay(24.hours)

        assertEquals(emptyList(), airingRunsAt)
    }

    @Test
    fun withoutAViewerLoggedInNoCheckPosts() = runTest {
        for (state in listOf(SessionState.Guest, SessionState.Lapsed(7))) {
            with(Setup(this, FakeSession(state))) {
                startOnDesktop()
                delay(1.hours)

                assertEquals(emptyList(), airingRunsAt, "$state")
            }
        }
    }

    // The network

    @Test
    fun theNetworkReturningRunsASyncWhenTheLastOneFailed() = onEachPlatform {
        step.answers += offline
        connectivity.online.value = false
        start()
        delay(1.minutes)
        assertEquals(1, syncs)

        connectivity.online.value = true
        delay(1.minutes)

        assertEquals(listOf(Automatic, Automatic), step.contexts)
    }

    @Test
    fun theNetworkReturningRunsNothingWhenTheLastSyncFinished() = onEachPlatform {
        start()
        delay(1.minutes)

        connectivity.online.value = false
        delay(1.minutes)
        connectivity.online.value = true
        delay(1.minutes)

        assertEquals(1, syncs)
    }

    @Test
    fun beingOnlineAllAlongIsNotAReturn() = onEachPlatform {
        step.answers += offline
        start()

        delay(10.minutes)

        assertEquals(1, syncs)
    }

    @Test
    fun aSyncThatFailsAfterTheNetworkReturnedRunsAgain() = onEachPlatform {
        step.answers += offline
        connectivity.online.value = false
        start()
        delay(0.5.seconds)

        connectivity.online.value = true
        delay(1.minutes)

        assertEquals(2, syncs)
    }

    // The Viewer's edits

    @Test
    fun quickEditsAreSentTogether3SecondsAfterTheLast() = onEachPlatform {
        start()
        delay(1.minutes)

        repeat(5) {
            edit()
            delay(2.seconds)
        }
        assertEquals(0, outbox.flushes.size, "2 seconds after the last")
        delay(1.seconds + AMoment)

        assertEquals(listOf(false), outbox.flushes)
        delay(1.hours)
        assertEquals(1, outbox.flushes.size)
    }

    @Test
    fun anEditThatCouldNotBeSentWaitsForAnotherTrigger() = onEachPlatform {
        outbox.outcome = FlushOutcome.Offline
        start()
        delay(1.minutes)
        connectivity.online.value = false
        edit()
        delay(1.hours)
        assertEquals(1, outbox.flushes.size)

        connectivity.online.value = true
        delay(AMoment)

        assertEquals(listOf(false, false), outbox.flushes)
        assertEquals(1, syncs, "the last Sync had finished")
    }

    @Test
    fun androidSendsOnLeavingTheApp() = triggersTest {
        startOnAndroid()
        delay(1.minutes)
        assertEquals(0, outbox.flushes.size, "it hasn't been open yet")
        toForeground()
        delay(1.minutes)
        edit()

        toBackgroundAndBack()

        assertEquals(1, outbox.flushes.size)
    }

    // Who for

    @Test
    fun nothingStartsForAGuestOrALapsedSession(): TestResult = runTest {
        for (state in listOf(SessionState.Guest, SessionState.Lapsed(7))) {
            for (start in Platforms) {
                with(Setup(this, FakeSession(state))) {
                    start()
                    delay(7.hours)
                    toBackgroundAndBack()
                    connectivity.online.value = false
                    delay(1.minutes)
                    connectivity.online.value = true
                    delay(1.minutes)

                    assertEquals(0, syncs, "$state")
                }
            }
        }
    }

    @Test
    fun theNetworkReturningStartsNothingOnceTheSessionIsOver() = runTest {
        for (state in listOf(SessionState.Guest, SessionState.Lapsed(7))) {
            val session = FakeSession(SessionState.LoggedIn(7))
            with(Setup(this, session)) {
                step.answers += offline
                connectivity.online.value = false
                startOnDesktop()
                delay(1.minutes)
                session.state.value = state

                connectivity.online.value = true
                delay(1.minutes)

                assertEquals(1, syncs, "$state: only the one that failed before")
            }
        }
    }

    private fun triggersTest(
        session: FakeSession = FakeSession(SessionState.LoggedIn(7)),
        test: suspend Setup.() -> Unit,
    ): TestResult = runTest { Setup(this, session).test() }

    /** Runs [test] once for each platform, whose triggers and first Sync its `start` starts. */
    private fun onEachPlatform(test: suspend PlatformSetup.() -> Unit): TestResult = runTest {
        for (platform in Platforms) PlatformSetup(Setup(this, FakeSession(SessionState.LoggedIn(7))), platform).test()
    }

    private class PlatformSetup(private val setup: Setup, private val platform: Setup.() -> Unit) {
        val step get() = setup.step
        val connectivity get() = setup.connectivity
        val outbox get() = setup.outbox
        fun edit() = setup.edit()
        val syncs get() = setup.syncs
        fun start() = setup.platform()
    }

    /** The triggers over a real runner with one step, which takes a second. */
    private class Setup(private val scope: TestScope, session: FakeSession) : LifecycleOwner {
        private val dispatchers = TestDispatcherProvider(StandardTestDispatcher(scope.testScheduler))

        val clock = SuspendableClock(scope.testClock())
        val step = OneSecondStep()
        val connectivity = FakeConnectivity()
        val outbox = FakeLibraryOutbox()
        val runner = SyncRunner(setOf(step), session, {}, clock, dispatchers)
        private val mark = RecordedMark()
        private val airingRuns = AiringRuns(
            PostAiringNotificationsUseCase({ flowOf(emptyList()) }, { flowOf(true) }, mark, NothingToPost, clock),
            session,
            dispatchers,
        )
        private val triggers =
            SyncTriggers({ runner }, { connectivity }, { outbox }, { airingRuns }, clock, dispatchers)

        /** When the Airing notifications that are due were posted outside of a Sync. */
        val airingRunsAt: List<Instant> get() = mark.runs

        /** How many Syncs have started. */
        val syncs: Int get() = step.contexts.size

        /** The Viewer changes something in the Library. */
        fun edit() {
            val now = clock.now()
            val oldest = outbox.pending.value?.oldestEditedAt ?: now
            outbox.pending.value = PendingEdits(count = 1, oldest, lastEditedAt = now)
        }

        // `createUnsafe`, because no test has a main thread for it to check.
        override val lifecycle = LifecycleRegistry.createUnsafe(this)

        fun startOnAndroid() {
            lifecycle.currentState = Lifecycle.State.CREATED
            triggers.startOnAndroid(lifecycle, scope.backgroundScope)
        }

        fun startOnDesktop() = triggers.startOnDesktop(scope.backgroundScope)

        fun toForeground() {
            lifecycle.currentState = Lifecycle.State.RESUMED
        }

        /** Leaves the app for a moment, and gives the return time to sync. */
        suspend fun toBackgroundAndBack() {
            lifecycle.currentState = Lifecycle.State.CREATED
            delay(AMoment)
            toForeground()
            delay(1.seconds + AMoment)
        }
    }

    /** Ends with the next of [answers], or Done when there is none. */
    private class OneSecondStep : SyncStep {
        override val order = 10
        val answers = ArrayDeque<SyncOutcome>()
        val contexts = mutableListOf<SyncContext>()

        override suspend fun run(context: SyncContext): SyncOutcome {
            contexts += context
            delay(1.seconds)
            return answers.removeFirstOrNull() ?: SyncOutcome.Done
        }
    }

    /** The mark of the Airing notifications, which every run moves. */
    private class RecordedMark : NotificationsRepository {
        val runs = mutableListOf<Instant>()

        override fun postedThrough() = flowOf<Instant?>(null)

        override suspend fun setPostedThrough(time: Instant) {
            runs += time
        }

        override suspend fun titleLanguage(): TitleLanguage? = null
    }

    private object NothingToPost : AiringNotifier {
        override suspend fun postEpisode(episode: LibraryEpisode, isFinal: Boolean, language: TitleLanguage?) = Unit

        override suspend fun postCombined(episodes: List<LibraryEpisode>, language: TitleLanguage?) = Unit
    }

    private companion object {
        val Automatic = SyncContext(viewerId = 7, startedByPerson = false, firstAfterLogin = false, full = false)

        val AMoment = 1.seconds / 1000

        /** Each platform with its app open. */
        val Platforms = listOf<Setup.() -> Unit>(
            {
                startOnAndroid()
                toForeground()
            },
            { startOnDesktop() },
        )
    }
}
