// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.launch

/** The Library. It follows the [session], which says whether someone is logged in. */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class LibraryViewModel(session: Session) :
    ContractViewModel<LibraryState, LibraryEvent, LibrarySideEffect>(stateFor(session.state.value)) {

    init {
        viewModelScope.launch {
            session.state.collect { sessionState -> updateState { stateFor(sessionState) } }
        }
    }

    override fun processEvent(event: LibraryEvent) {
        when (event) {
            LibraryEvent.LogInClicked -> emitSideEffect(LibrarySideEffect.OpenLogin)
        }
    }
}

private fun stateFor(session: SessionState): LibraryState = when (session) {
    SessionState.Guest -> LibraryState.Guest
    is SessionState.LoggedIn, is SessionState.Lapsed -> LibraryState.Viewer
}
