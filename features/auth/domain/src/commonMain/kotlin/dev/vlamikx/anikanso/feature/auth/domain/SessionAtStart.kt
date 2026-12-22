// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

import dev.vlamikx.anikanso.core.model.SessionState
import kotlin.time.Instant

/**
 * The Session the app starts with at [now]. Without a [token], a Viewer whose data is still on the device,
 * [storedViewerId], has a lapsed Session: only logout makes them a Guest (ADR-0069).
 */
fun sessionAtStart(token: ViewerToken?, storedViewerId: Int?, now: Instant): SessionState = when {
    token != null && now < token.expiresAt -> SessionState.LoggedIn(token.viewerId)
    token != null -> SessionState.Lapsed(token.viewerId)
    storedViewerId != null -> SessionState.Lapsed(storedViewerId)
    else -> SessionState.Guest
}
