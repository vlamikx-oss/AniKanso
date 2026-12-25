// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.feature.auth.domain.LoginRequest
import dev.vlamikx.anikanso.feature.auth.domain.OthersPendingEdits
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class TokenLoginViewModelTest {

    private val session = FakeSession()
    private val repository = FakeLoginRepository(session)
    private val page = LoginRequest(FakeLoginRepository.CLIENT, state = "1").url

    private fun viewModel() = TokenLoginViewModel(session, repository)

    @Test
    fun aniListsPageOpensOrItsLinkIsCopiedOnlyWhenAsked() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(TokenLoginState(), awaitState())

            viewModel.onEvent(TokenLoginEvent.OpenPageClicked)
            assertEquals(TokenLoginSideEffect.OpenPage(page), awaitSideEffect())

            viewModel.onEvent(TokenLoginEvent.CopyLinkClicked)
            assertEquals(TokenLoginSideEffect.CopyLink(page), awaitSideEffect())
        }
    }

    @Test
    fun aGoodTokenClosesTheScreen() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(TokenLoginState(), awaitState())

            viewModel.onEvent(
                TokenLoginEvent.LogInClicked(" https://anilist.co/pin#access_token=token-1&expires_in=1\n"),
            )
            assertEquals(TokenLoginState(isLoggingIn = true), awaitState())
            repository.answer.complete(Result.success(Unit))

            assertEquals(TokenLoginSideEffect.Close, awaitSideEffect())
        }
        assertEquals(listOf("token-1"), repository.checked)
    }

    @Test
    fun whatIsNoTokenIsNotSent() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(TokenLoginState(), awaitState())

            viewModel.onEvent(TokenLoginEvent.LogInClicked("hello"))
            assertEquals(TokenLoginState(problem = TokenLoginProblem.NotAToken), awaitState())

            viewModel.onEvent(TokenLoginEvent.Edited)
            assertEquals(TokenLoginState(), awaitState())
        }
        assertEquals(emptyList(), repository.checked)
    }

    @Test
    fun eachFailureSaysWhyAndTheTokenCanBeTriedAgain() = runViewModelTest {
        val failures = listOf(
            AppError.TokenRefused() to TokenLoginProblem.TokenRefused,
            AppError.Network() to TokenLoginProblem.Offline,
            AppError.NotAnswering() to TokenLoginProblem.NotAnswering,
            AppError.KeyringLocked() to TokenLoginProblem.KeyringLocked,
            AppError.Unknown() to TokenLoginProblem.Other,
        )
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(TokenLoginState(), awaitState())
            for ((error, problem) in failures) {
                viewModel.onEvent(TokenLoginEvent.LogInClicked("token-1"))
                assertEquals(TokenLoginState(isLoggingIn = true), awaitState())
                repository.answer.complete(Result.failure(error))
                assertEquals(TokenLoginState(problem = problem), awaitState())
            }
        }
        assertEquals(failures.map { "token-1" }, repository.checked)
    }

    @Test
    fun aKeyringThatOpensNowNeedsNoNewLogin() = runViewModelTest {
        session.state.value = SessionState.Lapsed(7)
        repository.onResume = { session.state.value = SessionState.LoggedIn(7) }

        viewModel().test {
            assertEquals(TokenLoginState(), awaitState())
            assertEquals(TokenLoginSideEffect.Close, awaitSideEffect())
        }
        assertEquals(emptyList(), repository.checked)
    }

    @Test
    fun aLoginWaitsForTheKeyringThatMayMakeItNeedless() = runViewModelTest {
        val prompt = CompletableDeferred<Unit>()
        session.state.value = SessionState.Lapsed(7)
        repository.onResume = {
            prompt.await()
            session.state.value = SessionState.LoggedIn(7)
        }
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(TokenLoginState(), awaitState())
            viewModel.onEvent(TokenLoginEvent.LogInClicked("token-1"))
            assertEquals(TokenLoginState(isLoggingIn = true), awaitState())

            prompt.complete(Unit)

            assertEquals(TokenLoginSideEffect.Close, awaitSideEffect())
        }
        assertEquals(emptyList(), repository.checked)
    }

    @Test
    fun someoneElsesChangesAreLostOnlyOnceTheUserAgrees() = runViewModelTest {
        val changes = OthersPendingEdits("kanso_reader", count = 3, "yuki_watches")
        repository.othersPendingEdits = changes
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(TokenLoginState(), awaitState())
            viewModel.onEvent(TokenLoginEvent.LogInClicked("token-1"))
            assertEquals(TokenLoginState(isLoggingIn = true), awaitState())
            assertEquals(TokenLoginState(isLoggingIn = true, asksAbout = changes), awaitState())

            viewModel.onEvent(TokenLoginEvent.LogInAnywayClicked)

            assertEquals(TokenLoginState(isLoggingIn = true), awaitState())
            repository.answer.complete(Result.success(Unit))
            assertEquals(TokenLoginSideEffect.Close, awaitSideEffect())
        }
    }

    @Test
    fun whoeverDoesNotAgreeLeavesTheLogin() = runViewModelTest {
        val changes = OthersPendingEdits("kanso_reader", count = 3, "yuki_watches")
        repository.othersPendingEdits = changes
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(TokenLoginState(), awaitState())
            viewModel.onEvent(TokenLoginEvent.LogInClicked("token-1"))
            assertEquals(TokenLoginState(isLoggingIn = true), awaitState())
            assertEquals(TokenLoginState(isLoggingIn = true, asksAbout = changes), awaitState())

            viewModel.onEvent(TokenLoginEvent.CancelClicked)

            assertEquals(TokenLoginSideEffect.Close, awaitSideEffect())
        }
        assertEquals(SessionState.Guest, session.state.value)
    }

    @Test
    fun theBackArrowClosesTheScreen() = runViewModelTest {
        val viewModel = viewModel()
        viewModel.test {
            assertEquals(TokenLoginState(), awaitState())

            viewModel.onEvent(TokenLoginEvent.BackClicked)

            assertEquals(TokenLoginSideEffect.Close, awaitSideEffect())
        }
    }

    @Test
    fun theLogNeverHoldsTheToken() {
        assertFalse("token-1" in TokenLoginEvent.LogInClicked("token-1").toString())
    }
}
