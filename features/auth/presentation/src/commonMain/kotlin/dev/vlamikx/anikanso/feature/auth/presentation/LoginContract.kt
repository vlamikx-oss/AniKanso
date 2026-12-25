// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.domain.OthersPendingEdits

// A debug build logs all of these, so none of them may hold a token or AniList's redirect.

/** How far the login is. */
@Immutable
internal sealed interface LoginState {

    /** AniList's page is open, on top of this screen. */
    data object Waiting : LoginState

    /** The user came back without approving AniKanso. */
    data object Cancelled : LoginState

    /** The user approved, and AniList is asked who they are. */
    data object LoggingIn : LoginState

    /** Someone else's Pending edits would be lost, so the user is asked first. */
    data class Asking(val changes: OthersPendingEdits) : LoginState

    data class Failed(val failure: LoadFailure) : LoginState
}

/** What happens on the login screen. */
internal sealed interface LoginEvent {

    /** The screen is in front, for the first time or again. [seenBefore] also counts before a process death. */
    data class Resumed(val seenBefore: Boolean) : LoginEvent

    /** Something else is in front, such as AniList's page. */
    data object Paused : LoginEvent

    data object OpenAgainClicked : LoginEvent

    data object TryAgainClicked : LoginEvent

    /** The device has nothing to open AniList's page with. */
    data object PageNotOpened : LoginEvent

    /** Log in, though it deletes the changes the user was asked about. */
    data object LogInAnywayClicked : LoginEvent

    /** Don't log in as someone else. */
    data object CancelClicked : LoginEvent

    data object BackClicked : LoginEvent
}

internal sealed interface LoginSideEffect {

    /** Open AniList's page at [url]. */
    data class OpenPage(val url: String) : LoginSideEffect

    /** Leave the screen: someone is logged in, or the user gave up. */
    data object Close : LoginSideEffect
}
