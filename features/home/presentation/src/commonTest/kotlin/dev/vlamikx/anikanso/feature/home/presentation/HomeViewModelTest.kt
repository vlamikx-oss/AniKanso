// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeViewModelTest {

    @Test
    fun itFollowsWhoIsUsingTheApp() = runViewModelTest {
        val session = FakeSession()
        val viewModel = HomeViewModel(session)

        viewModel.test {
            assertEquals(HomeState.Guest, awaitState())
            session.state.value = SessionState.LoggedIn(viewerId = 7)
            assertEquals(HomeState.Viewer(), awaitState())
            session.state.value = SessionState.Guest
            assertEquals(HomeState.Guest, awaitState())
        }
    }

    @Test
    fun aViewerWhoseSessionLapsedIsNoGuest() = runViewModelTest {
        HomeViewModel(FakeSession(SessionState.Lapsed(viewerId = 7))).test {
            assertEquals(HomeState.Viewer(lapsed = true), awaitState())
        }
    }

    @Test
    fun theLoginCardOpensWhatItOffers() = runViewModelTest {
        val viewModel = HomeViewModel(FakeSession())

        viewModel.test {
            assertEquals(HomeState.Guest, awaitState())
            viewModel.onEvent(HomeEvent.LogInClicked)
            assertEquals(HomeSideEffect.OpenLogin, awaitSideEffect())
            viewModel.onEvent(HomeEvent.BrowseDiscoverClicked)
            assertEquals(HomeSideEffect.OpenDiscover, awaitSideEffect())
        }
    }
}
