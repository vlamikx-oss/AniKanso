// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.HeartTaps
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.profile.api.Favourites
import dev.vlamikx.anikanso.feature.profile.api.Heart
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What a Viewer can do on the page of a person that a Guest can't: edit entries, and tap the heart. */
@Inject
internal class ViewerCredits(session: Session, private val favourites: Favourites, private val taps: HeartTaps) {
    /** Whether there is a Viewer, who has a Library. */
    val isThere: Flow<Boolean> = session.state.map { it != SessionState.Guest }.distinctUntilChanged()

    /** The heart of the person [id]. Null for a Guest. */
    fun heart(kind: PersonKind, id: Int): Flow<Heart?> = favourites.heart(kind.favouriteKind, id)

    /** Turns that heart over. [onLapsed] is called when the Viewer has to log in again for it. */
    fun tapHeart(kind: PersonKind, id: Int, onLapsed: () -> Unit) {
        val favouriteKind = kind.favouriteKind
        taps.tap(favouriteKind to id, toggle = { favourites.toggle(favouriteKind, id) }, onLapsed = onLapsed)
    }
}

private val PersonKind.favouriteKind: FavouriteKind
    get() = when (this) {
        PersonKind.CHARACTER -> FavouriteKind.CHARACTER
        PersonKind.STAFF -> FavouriteKind.STAFF
        PersonKind.STUDIO -> FavouriteKind.STUDIO
    }
