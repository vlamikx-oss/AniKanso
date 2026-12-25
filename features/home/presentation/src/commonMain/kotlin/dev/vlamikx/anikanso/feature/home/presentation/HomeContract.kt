// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.runtime.Immutable

/** What Home shows, which depends on who is using the app. */
@Immutable
internal sealed interface HomeState {

    /** Nobody is logged in: the login card. */
    data object Guest : HomeState

    /** The Viewer's page, also while their Session is [lapsed]. It has only its title and the lapsed banner so far. */
    data class Viewer(val lapsed: Boolean = false) : HomeState
}

/** What the user can do on Home. */
internal sealed interface HomeEvent {

    data object LogInClicked : HomeEvent

    data object BrowseDiscoverClicked : HomeEvent
}

internal sealed interface HomeSideEffect {

    data object OpenLogin : HomeSideEffect

    data object OpenDiscover : HomeSideEffect
}
