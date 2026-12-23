// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Immutable

/** What the Library shows, which depends on who is using the app. */
@Immutable
internal sealed interface LibraryState {

    /** Nobody is logged in: the login card. */
    data object Guest : LibraryState

    /** The Viewer's page, also while their Session is lapsed. It has only its title so far. */
    data object Viewer : LibraryState
}

/** What the user can do in the Library. */
internal sealed interface LibraryEvent {

    data object LogInClicked : LibraryEvent
}

internal sealed interface LibrarySideEffect {

    data object OpenLogin : LibrarySideEffect
}
