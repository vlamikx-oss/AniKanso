// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.feature.auth.domain.OthersPendingEdits

// A debug build logs all of these, so none of them may show a token.

/** The desktop's login: what stands under the field for the token, and whether AniList is being asked. */
@Immutable
internal data class TokenLoginState(
    val isLoggingIn: Boolean = false,
    val problem: TokenLoginProblem? = null,
    /** Someone else's Pending edits that the login would delete, which the user is asked about first. */
    val asksAbout: OthersPendingEdits? = null,
)

/** Why nobody is logged in. */
internal enum class TokenLoginProblem {
    /** What was pasted has another form than a token. */
    NotAToken,

    /** The token has expired, or AniList refuses it. */
    TokenRefused,
    Offline,
    NotAnswering,

    /** AniList accepts the token, and the keyring didn't open to keep it. */
    KeyringLocked,
    Other,
}

/** What happens on the desktop's login screen. */
internal sealed interface TokenLoginEvent {

    data object OpenPageClicked : TokenLoginEvent

    data object CopyLinkClicked : TokenLoginEvent

    /** The text in the field changed. */
    data object Edited : TokenLoginEvent

    /** The user wants to log in with [paste], the text in the field. */
    class LogInClicked(val paste: String) : TokenLoginEvent {
        override fun toString(): String = "LogInClicked"
    }

    /** Log in, though it deletes the changes the user was asked about. */
    data object LogInAnywayClicked : TokenLoginEvent

    /** Don't log in as someone else. */
    data object CancelClicked : TokenLoginEvent

    data object BackClicked : TokenLoginEvent
}

internal sealed interface TokenLoginSideEffect {

    /** Open AniList's page at [url] in the browser. */
    data class OpenPage(val url: String) : TokenLoginSideEffect

    /** Put [url] on the clipboard. */
    data class CopyLink(val url: String) : TokenLoginSideEffect

    /** Leave the screen: someone is logged in, or the user gave up. */
    data object Close : TokenLoginSideEffect
}
