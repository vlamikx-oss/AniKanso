// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.common.SyncStatus
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.resources.generated.resources.sync_failed
import dev.vlamikx.anikanso.core.resources.generated.resources.sync_failed_not_answering
import dev.vlamikx.anikanso.core.resources.generated.resources.sync_failed_offline
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** When the steps run, in what order and for whom (ADR-0067, ADR-0072). Each fake step takes a minute. */
class SyncRunnerTest {

    private val session = FakeSession(SessionState.LoggedIn(7))

    /** The order of each step that started, in turn. */
    private val started = mutableListOf<Int>()

    /** Every message so far. */
    private val posted = mutableListOf<AppMessage>()

    private val first = FakeStep(order = 10)
    private val second = FakeStep(order = 20)
    private val third = FakeStep(order = 30)

    private val offline = TemporaryFailure(Reason.Offline)
    private val rejected = SyncOutcome.Rejected(AppError.NotFound())

    private fun TestScope.runner(
        steps: Set<SyncStep> = setOf(third, first, second),
        session: FakeSession = this@SyncRunnerTest.session,
    ) = SyncRunner(
        steps,
        session,
        { posted += it },
        testClock(),
        TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
    )

    @Test
    fun theStepsRunByTheirOrder() = runTest {
        assertEquals(SyncOutcome.Done, runner().sync(SyncTrigger.Automatic))

        assertEquals(listOf(10, 20, 30), started)
    }

    @Test
    fun eachTriggerTellsTheStepsWhatItIsAndTheLaneToSendIn() = runTest {
        val runner = runner(setOf(first))

        for (trigger in SyncTrigger.entries) runner.sync(trigger)
        runner.syncNow()

        val person = SyncContext(viewerId = 7, startedByPerson = true, firstAfterLogin = false, full = true)
        assertEquals(
            listOf(
                SyncContext(viewerId = 7, startedByPerson = false, firstAfterLogin = false, full = false),
                SyncContext(viewerId = 7, startedByPerson = false, firstAfterLogin = true, full = true),
                person,
                person,
            ),
            first.contexts,
        )
        assertEquals(listOf(Lane.Later, Lane.Now, Lane.Now, Lane.Now), first.contexts.map { it.lane })
    }

    @Test
    fun nothingRunsUnlessAViewerIsLoggedIn() = runTest {
        val runner = runner()
        for (state in listOf(SessionState.Guest, SessionState.Lapsed(7))) {
            session.state.value = state

            for (trigger in SyncTrigger.entries) assertNull(runner.sync(trigger), "$trigger while $state")
        }

        assertEquals(emptyList(), started)
        assertEquals(SyncStatus(), runner.status.value)
    }

    @Test
    fun aSyncWaitsUntilTheStoredSessionIsRead() = runTest {
        val unread = FakeSession(SessionState.LoggedIn(7), readAfter = 5.seconds)

        assertEquals(SyncOutcome.Done, runner(session = unread).sync(SyncTrigger.Automatic))
    }

    @Test
    fun aRejectedStepDoesNotStopTheNextOnes() = runTest {
        second.answers += rejected

        assertEquals(rejected, runner().sync(SyncTrigger.Automatic))

        assertEquals(listOf(10, 20, 30), started)
    }

    @Test
    fun aStepThatThrowsOrTimesOutCountsAsRejected() = runTest {
        val bug = IllegalStateException("A bug")
        val throwing = FakeStep(order = 1) { throw bug }
        val timingOut = FakeStep(order = 2) { withTimeout(1.seconds) { delay(1.minutes) } }
        val runner = runner(setOf(throwing, timingOut, first))

        val outcome = assertIs<SyncOutcome.Rejected>(runner.sync(SyncTrigger.Automatic))

        assertEquals(bug, outcome.cause.cause)
        assertEquals(listOf(1, 2, 10), started)
        assertIs<SyncOutcome.Rejected>(runner.sync(SyncTrigger.Automatic), "the runner still runs")
    }

    @Test
    fun aTemporaryFailureOrARefusedTokenStopsTheSync() = runTest {
        for (stop in listOf(offline, TemporaryFailure(Reason.NotAnswering), SyncOutcome.TokenRefused)) {
            started.clear()
            second.answers += stop

            assertEquals(stop, runner().sync(SyncTrigger.Automatic))

            assertEquals(listOf(10, 20), started, "$stop")
        }
    }

    @Test
    fun theSyncStopsOnceTheSessionIsNoLongerTheOneItStartedFor() = runTest {
        val ends = mapOf(
            SessionState.Lapsed(7) to SyncOutcome.TokenRefused,
            SessionState.Guest to null,
            SessionState.LoggedIn(8) to null,
        )
        for ((state, outcome) in ends) {
            started.clear()
            session.state.value = SessionState.LoggedIn(7)
            val sync = async { runner().sync(SyncTrigger.Automatic) }
            delay(30.seconds)

            session.state.value = state

            assertEquals(outcome, sync.await(), "$state")
            assertEquals(listOf(10), started, "$state")
        }
    }

    @Test
    fun anAutomaticTriggerDuringASyncIsDroppedAndGetsItsOutcome() = runTest {
        first.answers += offline
        val runner = runner(setOf(first))
        val running = async { runner.sync(SyncTrigger.Automatic) }
        delay(30.seconds)

        assertEquals(offline, runner.sync(SyncTrigger.Automatic))

        assertEquals(offline, running.await())
        delay(10.minutes)
        assertEquals(1, first.contexts.size)
    }

    @Test
    fun triggersDuringASyncShareOneFollowUpAndItsOutcome() = runTest {
        val clock = testClock()
        first.answers += listOf(SyncOutcome.Done, rejected)
        val runner = runner(setOf(first))
        val running = async { runner.sync(SyncTrigger.Automatic) }
        delay(30.seconds)
        val login = async { runner.sync(SyncTrigger.Login) }
        val people = List(2) { async { runner.syncNow() } }

        assertEquals(SyncOutcome.Done, running.await())
        assertEquals(List(3) { rejected }, (listOf(login) + people).awaitAll())

        assertEquals(TestStart + 2.minutes, clock.now(), "each Sync took a minute, and there were two")
        assertEquals(
            SyncContext(viewerId = 7, startedByPerson = true, firstAfterLogin = true, full = true),
            first.contexts.last(),
        )
        assertEquals(2, first.contexts.size)
    }

    @Test
    fun anAutomaticTriggerNeverJoinsTheFollowUp() = runTest {
        first.answers += listOf(offline, SyncOutcome.Done)
        val runner = runner(setOf(first))
        launch { runner.sync(SyncTrigger.Automatic) }
        delay(30.seconds)
        val person = async { runner.syncNow() }
        delay(1.seconds)

        assertEquals(offline, runner.sync(SyncTrigger.Automatic))

        assertEquals(SyncOutcome.Done, person.await())
    }

    @Test
    fun aCallerWhoStopsWaitingDoesNotStopTheSync() = runTest {
        val runner = runner()
        val caller = launch { runner.syncNow() }
        delay(30.seconds)

        caller.cancelAndJoin()
        delay(10.minutes)

        assertEquals(listOf(10, 20, 30), started)
        assertEquals(SyncOutcome.Done, runner.status.value.lastOutcome)
    }

    @Test
    fun theStatusSaysWhetherASyncRunsAndHowAndWhenTheLastOneEnded() = runTest {
        first.answers += listOf(rejected, offline)
        val runner = runner(setOf(first))
        assertEquals(SyncStatus(running = false, lastOutcome = null, lastFinishedAt = null), runner.status.value)

        val sync = async { runner.sync(SyncTrigger.Automatic) }
        delay(30.seconds)
        assertEquals(SyncStatus(running = true), runner.status.value)
        sync.await()
        val finished = SyncStatus(lastOutcome = rejected, lastFinishedAt = TestStart + 1.minutes)
        assertEquals(finished, runner.status.value)

        runner.sync(SyncTrigger.Automatic)
        assertEquals(finished.copy(lastOutcome = offline), runner.status.value, "it didn't finish")
    }

    @Test
    fun theStatusStaysRunningUntilTheFollowUpEnds() = runTest {
        val runner = runner(setOf(first))
        launch { runner.sync(SyncTrigger.Automatic) }
        delay(30.seconds)
        launch { runner.syncNow() }

        delay(1.minutes)
        assertEquals(SyncStatus(true, SyncOutcome.Done, TestStart + 1.minutes), runner.status.value)

        delay(1.minutes)
        assertEquals(SyncStatus(false, SyncOutcome.Done, TestStart + 2.minutes), runner.status.value)
    }

    @Test
    fun aViewerWhoLogsInDuringAnothersSyncGetsTheirOwnAndTheirOwnStatus() = runTest {
        first.answers += listOf(SyncOutcome.Done, SyncOutcome.Done, offline)
        val runner = runner(setOf(first))
        runner.sync(SyncTrigger.Automatic)
        val old = async { runner.sync(SyncTrigger.Automatic) }
        delay(30.seconds)
        session.state.value = SessionState.LoggedIn(8)

        val login = async { runner.sync(SyncTrigger.Login) }

        assertNull(old.await())
        assertEquals(offline, login.await())
        assertEquals(listOf(7, 7, 8), first.contexts.map { it.viewerId })
        assertEquals(SyncStatus(lastOutcome = offline), runner.status.value, "nothing of theirs has finished")
    }

    @Test
    fun cancellingEndsTheSyncAndDropsTheNextOne() = runTest {
        val ended = mutableListOf<Int>()
        val slowToEnd = FakeStep(order = 1) {
            try {
                delay(1.minutes)
            } finally {
                withContext(NonCancellable) { delay(1.seconds) }
                ended += 1
            }
        }
        val runner = runner(setOf(slowToEnd, first))
        val running = async { runner.sync(SyncTrigger.Automatic) }
        delay(30.seconds)
        val next = async { runner.syncNow() }
        delay(1.seconds)

        runner.cancelRunning()

        assertEquals(listOf(1), ended, "it waits until nothing of the Sync runs any more")
        assertNull(running.await())
        assertNull(next.await())
        assertEquals(SyncStatus(), runner.status.value)
        delay(10.minutes)
        assertEquals(listOf(1), started)
        assertEquals(SyncOutcome.Done, runner.syncNow(), "the next Viewer's Sync runs")
    }

    @Test
    fun cancellingWhenNothingRunsForgetsTheLastSync() = runTest {
        val runner = runner()
        runner.syncNow()

        runner.cancelRunning()

        assertEquals(SyncStatus(), runner.status.value)
    }

    @Test
    fun aPersonsFailedSyncSaysWhyAndRetrySyncsAgain() = runTest {
        val texts = mapOf(
            offline to Res.string.sync_failed_offline,
            TemporaryFailure(Reason.NotAnswering) to Res.string.sync_failed_not_answering,
            rejected to Res.string.sync_failed,
        )
        val runner = runner(setOf(first))
        for ((outcome, text) in texts) {
            posted.clear()
            first.contexts.clear()
            first.answers += outcome

            runner.syncNow()

            assertEquals(MessageText.Plain(text), posted.single().text)
            assertEquals(Res.string.retry, posted.single().action?.label)

            posted.single().action?.run()
            delay(2.minutes)
            assertEquals(listOf(true, true), first.contexts.map { it.startedByPerson })
            assertEquals(1, posted.size, "the second one didn't fail")
        }
    }

    @Test
    fun everyOtherSyncFailsSilently() = runTest {
        val runner = runner(setOf(first))
        for (trigger in listOf(SyncTrigger.Automatic, SyncTrigger.Login)) {
            first.answers += offline
            runner.sync(trigger)
        }
        // The lapsed banner says it.
        first.answers += SyncOutcome.TokenRefused
        runner.syncNow()
        session.state.value = SessionState.Guest
        runner.syncNow()

        assertEquals(emptyList(), posted)
    }

    @Test
    fun peopleWhoShareASyncAreToldOnce() = runTest {
        first.answers += listOf(SyncOutcome.Done, offline)
        val runner = runner(setOf(first))
        launch { runner.sync(SyncTrigger.Automatic) }
        delay(30.seconds)

        List(2) { async { runner.syncNow() } }.awaitAll()

        assertEquals(1, posted.size)
    }

    /** Takes a minute and ends with the next of [answers], or Done when there is none. */
    private inner class FakeStep(override val order: Int, private val work: suspend () -> Unit = { delay(1.minutes) }) :
        SyncStep {

        val answers = ArrayDeque<SyncOutcome>()
        val contexts = mutableListOf<SyncContext>()

        override suspend fun run(context: SyncContext): SyncOutcome {
            started += order
            contexts += context
            work()
            return answers.removeFirstOrNull() ?: SyncOutcome.Done
        }
    }
}
