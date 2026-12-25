// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/** Who is using the app (ADR-0069). */
sealed interface SessionState {

    /** No Viewer is logged in. */
    data object Guest : SessionState

    /** The Viewer [viewerId] is logged in. */
    data class LoggedIn(val viewerId: Int) : SessionState

    /** The login of [viewerId] ran out or was refused. Their Library stays on the device; nothing is sent for them. */
    data class Lapsed(val viewerId: Int) : SessionState
}

/** Whose data is on the device, or null for a Guest. */
val SessionState.viewerIdOrNull: Int?
    get() = when (this) {
        SessionState.Guest -> null
        is SessionState.LoggedIn -> viewerId
        is SessionState.Lapsed -> viewerId
    }
