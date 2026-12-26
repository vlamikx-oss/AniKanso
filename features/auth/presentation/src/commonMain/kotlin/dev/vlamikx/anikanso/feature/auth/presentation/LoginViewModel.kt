// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.auth.domain.LoginAnswer
import dev.vlamikx.anikanso.feature.auth.domain.LoginRepository
import dev.vlamikx.anikanso.feature.auth.domain.LoginRequest
import dev.vlamikx.anikanso.feature.auth.domain.OthersPendingEdits
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The login. It opens AniList's page once by itself, waits for the redirect and checks the token in it. The screen closes
 * as soon as the [session] says someone is logged in, which in the Offline sample it does without the page.
 */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class LoginViewModel(
    private val session: Session,
    private val repository: LoginRepository,
    private val waitingLogin: WaitingLogin,
) : ContractViewModel<LoginState, LoginEvent, LoginSideEffect>(LoginState.Waiting) {

    /** The login on AniList's page. Null until this screen has opened it. */
    private var request: LoginRequest? = null

    /** The token AniList gave out for [request], until it turns out to be no good. */
    private var approvedToken: String? = null

    /** Opens AniList's page for the first time. */
    private var opening: Job? = null

    /** Completes once the user agrees to lose someone else's Pending edits. */
    private var agreed = CompletableDeferred<Unit>()

    /** Whether something has been in front of the screen since it was last resumed. */
    private var wasPaused = false

    private val onRedirect: (String) -> Unit = ::answered

    init {
        viewModelScope.launch {
            session.state.first { it is SessionState.LoggedIn }
            emitSideEffect(LoginSideEffect.Close)
        }
    }

    override fun processEvent(event: LoginEvent) {
        when (event) {
            is LoginEvent.Resumed -> resumed(event.seenBefore)

            LoginEvent.Paused -> wasPaused = true

            LoginEvent.OpenAgainClicked -> request?.let { emitSideEffect(LoginSideEffect.OpenPage(it.url)) }

            LoginEvent.TryAgainClicked -> approvedToken?.let(::check) ?: openPage()

            LoginEvent.PageNotOpened -> updateState { LoginState.Failed(LoadFailure.Other) }

            LoginEvent.LogInAnywayClicked -> agreed.complete(Unit)

            // The screen goes, and the login that waits for an answer with it.
            LoginEvent.CancelClicked, LoginEvent.BackClicked -> emitSideEffect(LoginSideEffect.Close)
        }
    }

    /** A redirect arrives before the screen is resumed, so a login that still waits then got none. */
    private fun resumed(seenBefore: Boolean) {
        val cameBack = wasPaused
        wasPaused = false
        when {
            session.state.value is SessionState.LoggedIn -> Unit

            request != null -> if (cameBack && currentState == LoginState.Waiting) showCancelled()

            // The process died meanwhile, and the login with it.
            seenBefore -> showCancelled()

            opening?.isActive != true -> opening = viewModelScope.launch {
                repository.resume()
                if (session.state.value !is SessionState.LoggedIn) openPage()
            }
        }
    }

    private fun showCancelled() = updateState { LoginState.Cancelled }

    /** Starts over with a new [request]. */
    private fun openPage() {
        val new = repository.newRequest()
        request = new
        waitingLogin.expect(onRedirect)
        updateState { LoginState.Waiting }
        emitSideEffect(LoginSideEffect.OpenPage(new.url))
    }

    private fun answered(redirect: String) {
        when (val answer = request?.answerIn(redirect)) {
            is LoginAnswer.Approved -> check(answer.token)
            LoginAnswer.Denied -> showCancelled()
            LoginAnswer.Invalid, null -> updateState { LoginState.Failed(LoadFailure.Other) }
        }
    }

    private fun check(token: String) {
        updateState { LoginState.LoggingIn }
        viewModelScope.launch {
            repository.logIn(token, ::ask).onFailure { error ->
                val failure = LoadFailure.of(error)
                // Without an answer from AniList the token may still be good, and the user needn't approve again.
                approvedToken = token.takeIf { failure != LoadFailure.Other }
                updateState { LoginState.Failed(failure) }
            }
        }
    }

    private suspend fun ask(changes: OthersPendingEdits) {
        agreed = CompletableDeferred()
        updateState { LoginState.Asking(changes) }
        agreed.await()
        updateState { LoginState.LoggingIn }
    }

    override fun onCleared() = waitingLogin.stop(onRedirect)
}
