// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryViewModelTest {

    @Test
    fun itFollowsWhoIsUsingTheApp() = runViewModelTest {
        val session = FakeSession()
        val viewModel = LibraryViewModel(session)

        viewModel.test {
            assertEquals(LibraryState.Guest, awaitState())
            session.state.value = SessionState.LoggedIn(viewerId = 7)
            assertEquals(LibraryState.Viewer, awaitState())
            session.state.value = SessionState.Guest
            assertEquals(LibraryState.Guest, awaitState())
        }
    }

    @Test
    fun aViewerWhoseSessionLapsedIsNoGuest() = runViewModelTest {
        LibraryViewModel(FakeSession(SessionState.Lapsed(viewerId = 7))).test {
            assertEquals(LibraryState.Viewer, awaitState())
        }
    }

    @Test
    fun theLoginCardOpensWhatItOffers() = runViewModelTest {
        val viewModel = LibraryViewModel(FakeSession())

        viewModel.test {
            assertEquals(LibraryState.Guest, awaitState())
            viewModel.onEvent(LibraryEvent.LogInClicked)
            assertEquals(LibrarySideEffect.OpenLogin, awaitSideEffect())
        }
    }
}
