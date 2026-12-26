// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.ContractViewModelTurbine
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

/** The question whether to log out, and what each answer does. */
class LogOutViewModelTest {

    private val session = FakeSession(SessionState.LoggedIn(7))
    private val outbox = FakeLibraryOutbox()
    private val repository = FakeLoginRepository(session)

    private fun viewModel() = LogOutViewModel(session, outbox, repository)

    @Test
    fun withNothingToLoseItLogsOutAndCloses() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            awaitQuestion(LogOutState(pendingEdits = 0))

            viewModel.onEvent(LogOutEvent.LogOutClicked)

            assertEquals(LogOutSideEffect.Close, awaitSideEffect())
        }
        assertEquals(1, repository.logouts)
        assertEquals(emptyList(), outbox.flushes)
    }

    @Test
    fun itSyncsWithSomeoneWaitingAndThenLogsOut() = runViewModelTest {
        waiting(count = 3)
        outbox.flushesFor = 1.minutes
        val viewModel = viewModel()
        viewModel.test {
            awaitQuestion(LogOutState(pendingEdits = 3))

            viewModel.onEvent(LogOutEvent.SyncAndLogOutClicked)
            assertEquals(LogOutState(pendingEdits = 3, sending = true), awaitState())
            assertEquals(0, repository.logouts, "not before everything is sent")
            // A second press while it runs asks for nothing more.
            viewModel.onEvent(LogOutEvent.SyncAndLogOutClicked)

            assertEquals(LogOutSideEffect.Close, awaitSideEffect())
        }
        assertEquals(1, repository.logouts)
        assertEquals(listOf(true), outbox.flushes)
    }

    @Test
    fun whatCouldNotBeSentStaysAndNobodyIsLoggedOut() = runViewModelTest {
        val reasons = mapOf(
            FlushOutcome.Offline to LoadFailure.Offline,
            FlushOutcome.NotAnswering to LoadFailure.NotAnswering,
            FlushOutcome.SomeLeft to LoadFailure.Other,
        )
        waiting(count = 3)
        val viewModel = viewModel()
        viewModel.test {
            awaitQuestion(LogOutState(pendingEdits = 3))
            var before = LogOutState(pendingEdits = 3)
            for ((outcome, reason) in reasons) {
                outbox.outcome = outcome

                viewModel.onEvent(LogOutEvent.SyncAndLogOutClicked)

                assertEquals(before.copy(sending = true, failure = null), awaitState())
                before = LogOutState(pendingEdits = 3, failure = reason)
                assertEquals(before, awaitState())
            }
        }
        assertEquals(0, repository.logouts)
    }

    /** Such as an episode logged from a notification while the rest was on its way. */
    @Test
    fun aChangeMadeWhileItSyncsKeepsTheUserLoggedIn() = runViewModelTest {
        waiting(count = 3)
        outbox.outcome = FlushOutcome.NotLoggedIn
        outbox.flushesFor = 1.minutes
        val viewModel = viewModel()
        viewModel.test {
            awaitQuestion(LogOutState(pendingEdits = 3))
            viewModel.onEvent(LogOutEvent.SyncAndLogOutClicked)
            assertEquals(LogOutState(pendingEdits = 3, sending = true), awaitState())

            // The count of the question stays while it is being answered.
            waiting(count = 1)

            assertEquals(LogOutState(pendingEdits = 1), awaitState())
        }
        assertEquals(0, repository.logouts)
    }

    @Test
    fun loggingOutAnywaySendsNothing() = runViewModelTest {
        waiting(count = 3)
        val viewModel = viewModel()
        viewModel.test {
            awaitQuestion(LogOutState(pendingEdits = 3))

            viewModel.onEvent(LogOutEvent.LogOutClicked)

            assertEquals(LogOutSideEffect.Close, awaitSideEffect())
        }
        assertEquals(1, repository.logouts)
        assertEquals(emptyList(), outbox.flushes)
    }

    @Test
    fun aLapsedSessionLeadsToTheLogin() = runViewModelTest {
        waiting(count = 1)
        val viewModel = viewModel()
        viewModel.test {
            awaitQuestion(LogOutState(pendingEdits = 1))

            session.state.value = SessionState.Lapsed(7)
            assertEquals(LogOutState(pendingEdits = 1, lapsed = true), awaitState())
            viewModel.onEvent(LogOutEvent.LogInClicked)

            assertEquals(LogOutSideEffect.OpenLogin, awaitSideEffect())
        }
    }

    @Test
    fun cancellingOnlyCloses() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            awaitQuestion(LogOutState(pendingEdits = 0))

            viewModel.onEvent(LogOutEvent.CancelClicked)

            assertEquals(LogOutSideEffect.Close, awaitSideEffect())
        }
        assertEquals(0, repository.logouts)
    }

    @Test
    fun cancellingWhileItSyncsKeepsTheUserLoggedIn() = runViewModelTest {
        waiting(count = 3)
        outbox.flushesFor = 1.minutes
        val viewModel = viewModel()
        viewModel.test {
            awaitQuestion(LogOutState(pendingEdits = 3))
            viewModel.onEvent(LogOutEvent.SyncAndLogOutClicked)
            assertEquals(LogOutState(pendingEdits = 3, sending = true), awaitState())

            viewModel.onEvent(LogOutEvent.CancelClicked)

            assertEquals(LogOutSideEffect.Close, awaitSideEffect())
            delay(2.minutes)
        }
        assertEquals(0, repository.logouts)
    }

    @Test
    fun aRemovalThatCouldStillBeUndoneIsAskedAboutAndStaysAfterCancelling() = runViewModelTest {
        outbox.undoable = PendingEdits(1, oldestEditedAt = TestStart)
        val viewModel = viewModel()
        viewModel.test {
            awaitQuestion(LogOutState(pendingEdits = 1))

            viewModel.onEvent(LogOutEvent.CancelClicked)

            assertEquals(LogOutSideEffect.Close, awaitSideEffect())
        }
        assertEquals(1, outbox.pending.value?.count)
    }

    /** From a link, for one. */
    @Test
    fun aGuestIsAskedNothing() = runViewModelTest {
        session.state.value = SessionState.Guest
        viewModel().test {
            awaitQuestion(LogOutState(pendingEdits = 0))
            assertEquals(LogOutSideEffect.Close, awaitSideEffect())
        }
    }

    private fun waiting(count: Int) {
        outbox.pending.value = PendingEdits(count, oldestEditedAt = TestStart)
    }

    private suspend fun ContractViewModelTurbine<LogOutState, LogOutSideEffect>.awaitQuestion(question: LogOutState) {
        assertEquals(LogOutState(), awaitState())
        assertEquals(question, awaitState())
    }
}
