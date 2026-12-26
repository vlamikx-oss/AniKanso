// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.auth.domain.LoginRepository
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Asks whether to log out, and what to do with the changes that wait in the [outbox]. The logout itself leads the app to
 * Home, so nothing is left to do here once it began.
 */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class LogOutViewModel(
    session: Session,
    private val outbox: LibraryOutbox,
    private val repository: LoginRepository,
) : ContractViewModel<LogOutState, LogOutEvent, LogOutSideEffect>(LogOutState()) {

    private var sendingJob: Job? = null

    init {
        // An undo that is still offered would be lost with the logout. The changes to ask about include those removals.
        outbox.settleRemovals()
        viewModelScope.launch {
            combine(session.state, outbox.pending) { state, pending -> state to (pending?.count ?: 0) }
                .collect { (state, pendingEdits) ->
                    if (state == SessionState.Guest) emitSideEffect(LogOutSideEffect.Close)
                    updateState {
                        // While they are sent they grow fewer, and the question must not change under the user.
                        copy(
                            pendingEdits = if (sending) this.pendingEdits else pendingEdits,
                            lapsed = state is SessionState.Lapsed,
                        )
                    }
                }
        }
    }

    override fun processEvent(event: LogOutEvent) {
        when (event) {
            LogOutEvent.LogOutClicked -> {
                sendingJob?.cancel()
                viewModelScope.launch { repository.logOut() }
            }

            LogOutEvent.SyncAndLogOutClicked -> syncAndLogOut()

            LogOutEvent.LogInClicked -> emitSideEffect(LogOutSideEffect.OpenLogin)

            LogOutEvent.CancelClicked -> {
                // What was sent stays sent, but nobody is logged out any more.
                sendingJob?.cancel()
                emitSideEffect(LogOutSideEffect.Close)
            }
        }
    }

    private fun syncAndLogOut() {
        if (currentState.sending) return
        updateState { copy(sending = true, failure = null) }
        sendingJob = viewModelScope.launch {
            val failure = outbox.flush(someoneWaits = true).toLoadFailure()
            val left = outbox.pending.first()?.count ?: 0
            if (left == 0) {
                repository.logOut()
            } else {
                updateState { copy(pendingEdits = left, sending = false, failure = failure) }
            }
        }
    }
}

/** Why something is left in the Outbox. Null when the login is refused, which the dialog says by itself. */
private fun FlushOutcome.toLoadFailure(): LoadFailure? = when (this) {
    FlushOutcome.Offline -> LoadFailure.Offline
    FlushOutcome.NotAnswering -> LoadFailure.NotAnswering
    FlushOutcome.NotLoggedIn -> null
    FlushOutcome.Done, FlushOutcome.SomeLeft -> LoadFailure.Other
}
