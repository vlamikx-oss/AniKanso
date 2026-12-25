// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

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

/** Home. It follows the [session], which says whether someone is logged in. */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class HomeViewModel(session: Session) :
    ContractViewModel<HomeState, HomeEvent, HomeSideEffect>(stateFor(session.state.value)) {

    init {
        viewModelScope.launch {
            session.state.collect { sessionState -> updateState { stateFor(sessionState) } }
        }
    }

    override fun processEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.LogInClicked -> emitSideEffect(HomeSideEffect.OpenLogin)
            HomeEvent.BrowseDiscoverClicked -> emitSideEffect(HomeSideEffect.OpenDiscover)
        }
    }
}

private fun stateFor(session: SessionState): HomeState = when (session) {
    SessionState.Guest -> HomeState.Guest
    is SessionState.LoggedIn -> HomeState.Viewer()
    is SessionState.Lapsed -> HomeState.Viewer(lapsed = true)
}
