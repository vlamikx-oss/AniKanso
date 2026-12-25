// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.MessageSource
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** What a login, a lapse and a logout do to background work (ADR-0069), through the real [SyncRunner]. */
class BackgroundWorkTest {

    private val viewer = SessionState.LoggedIn(7)

    @Test
    fun aLoginStartsItAndRunsTheFirstSyncInTheNowLane() = workTest(FakeSession()) { session, job, step ->
        assertEquals(emptyList(), job.calls, "a Guest has none")

        session.state.value = viewer
        delay(1.seconds)

        assertEquals(listOf("start"), job.calls)
        assertEquals(
            listOf(SyncContext(viewerId = 7, startedByPerson = false, firstAfterLogin = true, full = true)),
            step.contexts,
        )
        assertEquals(Lane.Now, step.contexts.single().lane)
    }

    @Test
    fun aStartWithAViewerStartsItOnceTheSessionIsRead() =
        workTest(FakeSession(viewer, readAfter = 5.seconds)) { _, job, step ->
            assertEquals(emptyList(), job.calls)

            delay(5.seconds)

            assertEquals(listOf("start"), job.calls)
            assertEquals(emptyList(), step.contexts, "SyncTriggers runs the Sync of a start")
        }

    @Test
    fun aLogoutStopsIt() = workTest(FakeSession(viewer)) { session, job, _ ->
        session.state.value = SessionState.Guest
        delay(1.seconds)

        assertEquals(listOf("start", "stop"), job.calls)
    }

    @Test
    fun aLapsedSessionSendsNothingUntilTheNextLogin() = workTest(FakeSession(viewer)) { session, job, step ->
        session.state.value = SessionState.Lapsed(7)
        delay(1.seconds)
        assertEquals(listOf("start"), job.calls)
        assertEquals(emptyList(), step.contexts)

        session.state.value = viewer
        delay(1.seconds)

        assertEquals(listOf("start", "start"), job.calls)
        assertEquals(listOf(true), step.contexts.map { it.firstAfterLogin })
    }

    @Test
    fun aStartWithoutAViewerStartsNothing() = runTest {
        for (state in listOf(SessionState.Guest, SessionState.Lapsed(7))) {
            workTestIn(this, FakeSession(state)) { _, job, step ->
                assertEquals(emptyList(), job.calls, "$state")
                assertEquals(emptyList(), step.contexts, "$state")
            }
        }
    }

    @Test
    fun messageSourcesRunWhoeverUsesTheApp() = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        var running = 0
        val source = MessageSource {
            running++
            awaitCancellation()
        }
        val runner = SyncRunner(emptySet(), FakeSession(), {}, testClock(), dispatchers)

        BackgroundWork(FakeSession(), { runner }, { emptySet() }, { setOf(source) }, dispatchers).start(backgroundScope)
        delay(1.seconds)

        assertEquals(1, running)
    }

    private fun workTest(session: FakeSession, test: suspend (FakeSession, FakeJob, FakeStep) -> Unit): TestResult =
        runTest { workTestIn(this, session, test) }

    /** Starts the background work, gives it a moment, and runs [test]. */
    private suspend fun workTestIn(
        scope: TestScope,
        session: FakeSession,
        test: suspend (FakeSession, FakeJob, FakeStep) -> Unit,
    ) {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(scope.testScheduler))
        val job = FakeJob()
        val step = FakeStep()
        val runner = SyncRunner(setOf(step), session, {}, scope.testClock(), dispatchers)
        BackgroundWork(session, { runner }, { setOf(job) }, { emptySet() }, dispatchers).start(scope.backgroundScope)
        delay(1.seconds)
        test(session, job, step)
    }

    private class FakeJob : BackgroundJob {
        val calls = mutableListOf<String>()

        override fun start() {
            calls += "start"
        }

        override fun stop() {
            calls += "stop"
        }
    }

    private class FakeStep : SyncStep {
        override val order = 10
        val contexts = mutableListOf<SyncContext>()

        override suspend fun run(context: SyncContext): SyncOutcome {
            contexts += context
            return SyncOutcome.Done
        }
    }
}
