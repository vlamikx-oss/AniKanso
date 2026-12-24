// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.ui.LoadFailure

/** The question whether to log out. */
@Immutable
internal data class LogOutState(
    /** How many Library entries have a Pending edit, which a logout would lose. Null until that is known, which is quick. */
    val pendingEdits: Int? = null,
    /** Whether AniList no longer accepts the login, so nothing can be sent. */
    val lapsed: Boolean = false,
    /** While the changes are being sent, before the logout. */
    val sending: Boolean = false,
    /** Why the changes couldn't be sent, so nobody was logged out. */
    val failure: LoadFailure? = null,
)

/** What the user can answer. */
internal sealed interface LogOutEvent {

    /** Log out now, whatever is lost. */
    data object LogOutClicked : LogOutEvent

    /** Send the changes, and log out only once AniList has them all. */
    data object SyncAndLogOutClicked : LogOutEvent

    data object LogInClicked : LogOutEvent

    data object CancelClicked : LogOutEvent
}

internal sealed interface LogOutSideEffect {

    /** Close the dialog: the user changed their mind, or there is nobody to log out. */
    data object Close : LogOutSideEffect

    data object OpenLogin : LogOutSideEffect
}
