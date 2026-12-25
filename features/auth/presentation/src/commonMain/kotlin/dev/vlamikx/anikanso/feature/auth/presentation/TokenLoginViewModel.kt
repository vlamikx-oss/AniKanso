// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.auth.domain.LoginRepository
import dev.vlamikx.anikanso.feature.auth.domain.OthersPendingEdits
import dev.vlamikx.anikanso.feature.auth.domain.tokenIn
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The desktop's login, with the token the user copies from AniList's page. If the Session lapsed because the keyring stayed
 * locked, it first asks to unlock that again. The screen closes as soon as the [session] says someone is logged in, which
 * in the Offline sample it does at once.
 */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class TokenLoginViewModel(private val session: Session, private val repository: LoginRepository) :
    ContractViewModel<TokenLoginState, TokenLoginEvent, TokenLoginSideEffect>(TokenLoginState()) {

    private val request by lazy(LazyThreadSafetyMode.NONE) { repository.newRequest() }

    private val resuming = viewModelScope.launch { repository.resume() }

    /** Completes once the user agrees to lose someone else's Pending edits. */
    private var agreed = CompletableDeferred<Unit>()

    init {
        viewModelScope.launch {
            session.state.first { it is SessionState.LoggedIn }
            emitSideEffect(TokenLoginSideEffect.Close)
        }
    }

    override fun processEvent(event: TokenLoginEvent) {
        when (event) {
            TokenLoginEvent.OpenPageClicked -> emitSideEffect(TokenLoginSideEffect.OpenPage(request.url))

            TokenLoginEvent.CopyLinkClicked -> emitSideEffect(TokenLoginSideEffect.CopyLink(request.url))

            TokenLoginEvent.Edited -> updateState { copy(problem = null) }

            is TokenLoginEvent.LogInClicked -> logIn(event.paste)

            TokenLoginEvent.LogInAnywayClicked -> agreed.complete(Unit)

            // The screen goes, and the login that waits for an answer with it.
            TokenLoginEvent.CancelClicked, TokenLoginEvent.BackClicked -> emitSideEffect(TokenLoginSideEffect.Close)
        }
    }

    private fun logIn(paste: String) {
        if (currentState.isLoggingIn || paste.isBlank()) return
        val token = tokenIn(paste)
        if (!repository.isToken(token)) {
            updateState { copy(problem = TokenLoginProblem.NotAToken) }
            return
        }
        updateState { TokenLoginState(isLoggingIn = true) }
        viewModelScope.launch {
            // The keyring may still be asking. If it opens and the lapsed Session goes on, there is nothing to log in to.
            resuming.join()
            if (session.state.value is SessionState.LoggedIn) return@launch
            // Once it succeeds the screen closes, so it says "Logging in…" until then.
            repository.logIn(token, ::ask).onFailure { updateState { TokenLoginState(problem = problemOf(it)) } }
        }
    }

    private suspend fun ask(changes: OthersPendingEdits) {
        agreed = CompletableDeferred()
        updateState { copy(asksAbout = changes) }
        agreed.await()
        updateState { copy(asksAbout = null) }
    }
}

private fun problemOf(error: Throwable): TokenLoginProblem = when (error) {
    is AppError.TokenRefused -> TokenLoginProblem.TokenRefused

    is AppError.KeyringLocked -> TokenLoginProblem.KeyringLocked

    else -> when (LoadFailure.of(error)) {
        LoadFailure.Offline -> TokenLoginProblem.Offline
        LoadFailure.NotAnswering -> TokenLoginProblem.NotAnswering
        LoadFailure.Other -> TokenLoginProblem.Other
    }
}
