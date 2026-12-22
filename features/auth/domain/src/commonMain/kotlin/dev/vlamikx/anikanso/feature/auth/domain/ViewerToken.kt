// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

import kotlin.time.Instant

/** A token AniList gave out at a login: the [value] to send, whose it is, and when AniList stops accepting it. */
class ViewerToken(val value: String, val viewerId: Int, val expiresAt: Instant) {

    /** Whether AniList still accepts it at [now], unless the Viewer revoked it. */
    fun isGoodAt(now: Instant): Boolean = now < expiresAt

    /** Leaves [value] out, so that no log or crash message can hold it. */
    override fun toString(): String = "ViewerToken(viewerId=$viewerId, expiresAt=$expiresAt)"
}
