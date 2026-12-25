// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.ContractViewModelTurbine
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.domain.LoginRequest
import dev.vlamikx.anikanso.feature.auth.domain.OthersPendingEdits
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlin.test.Test
import kotlin.test.assertEquals

class LoginViewModelTest {

    private val session = FakeSession()
    private val repository = FakeLoginRepository(session)
    private val waitingLogin = WaitingLogin()

    private fun viewModel() = LoginViewModel(session, repository, waitingLogin)

    @Test
    fun anApprovedLoginClosesTheScreen() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)

            comeBack(viewModel) { waitingLogin.arrived(approval(login = 1)) }
            assertEquals(LoginState.LoggingIn, awaitState())
            repository.answer.complete(Result.success(Unit))

            assertEquals(LoginSideEffect.Close, awaitSideEffect())
            assertEquals(listOf("token-1"), repository.checked)
        }
    }

    @Test
    fun thePageOpensOncePerVisitAndAgainWhenAsked() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)
            // Such as a rotation right after it opened.
            viewModel.onEvent(LoginEvent.Resumed(seenBefore = true))

            viewModel.onEvent(LoginEvent.OpenAgainClicked)

            assertEquals(page(login = 1), awaitSideEffect())
        }
    }

    @Test
    fun comingBackWithoutARedirectIsNoLogin() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)

            comeBack(viewModel)
            assertEquals(LoginState.Cancelled, awaitState())

            viewModel.onEvent(LoginEvent.TryAgainClicked)
            assertEquals(LoginState.Waiting, awaitState())
            assertEquals(page(login = 2), awaitSideEffect())
        }
    }

    @Test
    fun aRefusalOnAniListsPageIsNoErrorEither() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)

            comeBack(viewModel) { waitingLogin.arrived("anikanso://auth#error=access_denied&state=1") }

            assertEquals(LoginState.Cancelled, awaitState())
        }
    }

    /** Someone may look something up in the app, and then go on in the browser. */
    @Test
    fun anApprovalAfterComingBackStillCounts() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)
            comeBack(viewModel)
            assertEquals(LoginState.Cancelled, awaitState())

            waitingLogin.arrived(approval(login = 1))

            assertEquals(LoginState.LoggingIn, awaitState())
        }
    }

    @Test
    fun aRedirectWithAnotherStateFailsTheLogin() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)

            waitingLogin.arrived(approval(login = 2))

            assertEquals(LoginState.Failed(LoadFailure.Other), awaitState())
        }
        assertEquals(emptyList(), repository.checked)
    }

    @Test
    fun aRedirectThatArrivesTwiceCountsOnce() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)

            repeat(2) { waitingLogin.arrived(approval(login = 1)) }

            assertEquals(LoginState.LoggingIn, awaitState())
            repository.answer.complete(Result.success(Unit))
            assertEquals(LoginSideEffect.Close, awaitSideEffect())
        }
        assertEquals(listOf("token-1"), repository.checked)
    }

    @Test
    fun aTokenAniListDidNotAnswerAboutIsCheckedAgain() = runViewModelTest {
        val failures = listOf(
            AppError.Network() to LoadFailure.Offline,
            AppError.NotAnswering() to LoadFailure.NotAnswering,
        )
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)
            waitingLogin.arrived(approval(login = 1))
            for ((error, failure) in failures) {
                assertEquals(LoginState.LoggingIn, awaitState())
                repository.answer.complete(Result.failure(error))
                assertEquals(LoginState.Failed(failure), awaitState())

                viewModel.onEvent(LoginEvent.TryAgainClicked)
            }
            assertEquals(LoginState.LoggingIn, awaitState())
            repository.answer.complete(Result.success(Unit))
            assertEquals(LoginSideEffect.Close, awaitSideEffect())
        }
        assertEquals(List(3) { "token-1" }, repository.checked)
    }

    @Test
    fun aRefusedTokenNeedsANewApproval() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)
            waitingLogin.arrived(approval(login = 1))
            assertEquals(LoginState.LoggingIn, awaitState())
            repository.answer.complete(Result.failure(AppError.TokenRefused()))
            assertEquals(LoginState.Failed(LoadFailure.Other), awaitState())

            viewModel.onEvent(LoginEvent.TryAgainClicked)

            assertEquals(LoginState.Waiting, awaitState())
            assertEquals(page(login = 2), awaitSideEffect())
        }
    }

    @Test
    fun aLoginThatNeedsNoPageOpensNone() = runViewModelTest {
        repository.onResume = { session.state.value = SessionState.LoggedIn(7) }
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(LoginState.Waiting, awaitState())

            viewModel.onEvent(LoginEvent.Resumed(seenBefore = false))

            assertEquals(LoginSideEffect.Close, awaitSideEffect())
        }
    }

    @Test
    fun someoneElsesChangesAreLostOnlyOnceTheUserAgrees() = runViewModelTest {
        val changes = OthersPendingEdits("kanso_reader", count = 3, "yuki_watches")
        repository.othersPendingEdits = changes
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)
            waitingLogin.arrived(approval(login = 1))
            assertEquals(LoginState.LoggingIn, awaitState())
            assertEquals(LoginState.Asking(changes), awaitState())

            viewModel.onEvent(LoginEvent.LogInAnywayClicked)

            assertEquals(LoginState.LoggingIn, awaitState())
            repository.answer.complete(Result.success(Unit))
            assertEquals(LoginSideEffect.Close, awaitSideEffect())
        }
    }

    @Test
    fun whoeverDoesNotAgreeLeavesTheLogin() = runViewModelTest {
        val changes = OthersPendingEdits("kanso_reader", count = 3, "yuki_watches")
        repository.othersPendingEdits = changes
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)
            waitingLogin.arrived(approval(login = 1))
            assertEquals(LoginState.LoggingIn, awaitState())
            assertEquals(LoginState.Asking(changes), awaitState())

            viewModel.onEvent(LoginEvent.CancelClicked)

            assertEquals(LoginSideEffect.Close, awaitSideEffect())
        }
        assertEquals(SessionState.Guest, session.state.value)
    }

    @Test
    fun withoutABrowserTheLoginFails() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            opensPage(viewModel, login = 1)

            viewModel.onEvent(LoginEvent.PageNotOpened)

            assertEquals(LoginState.Failed(LoadFailure.Other), awaitState())
        }
    }

    @Test
    fun aWaitingLoginDoesNotSurviveTheProcess() = runViewModelTest {
        val viewModel = viewModel()
        waitingLogin.arrived(approval(login = 1))
        viewModel.test {
            assertEquals(LoginState.Waiting, awaitState())

            viewModel.onEvent(LoginEvent.Resumed(seenBefore = true))

            assertEquals(LoginState.Cancelled, awaitState())
        }
        assertEquals(emptyList(), repository.checked)
    }

    @Test
    fun whoeverIsLoggedInAlreadyLeavesAtOnce() = runViewModelTest {
        session.state.value = SessionState.LoggedIn(7)
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(LoginState.Waiting, awaitState())
            viewModel.onEvent(LoginEvent.Resumed(seenBefore = false))

            assertEquals(LoginSideEffect.Close, awaitSideEffect())
        }
    }

    @Test
    fun theBackArrowClosesTheScreen() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(LoginState.Waiting, awaitState())

            viewModel.onEvent(LoginEvent.BackClicked)

            assertEquals(LoginSideEffect.Close, awaitSideEffect())
        }
    }

    private suspend fun ContractViewModelTurbine<LoginState, LoginSideEffect>.opensPage(
        viewModel: LoginViewModel,
        login: Int,
    ) {
        assertEquals(LoginState.Waiting, awaitState())
        viewModel.onEvent(LoginEvent.Resumed(seenBefore = false))
        assertEquals(page(login), awaitSideEffect())
    }

    /** AniList's page covers the screen and goes away again, after [redirect]. */
    private fun comeBack(viewModel: LoginViewModel, redirect: () -> Unit = {}) {
        viewModel.onEvent(LoginEvent.Paused)
        redirect()
        viewModel.onEvent(LoginEvent.Resumed(seenBefore = true))
    }

    private fun page(login: Int) =
        LoginSideEffect.OpenPage(LoginRequest(FakeLoginRepository.CLIENT, state = "$login").url)

    private fun approval(login: Int) = "anikanso://auth#access_token=token-$login&token_type=Bearer&state=$login"
}
