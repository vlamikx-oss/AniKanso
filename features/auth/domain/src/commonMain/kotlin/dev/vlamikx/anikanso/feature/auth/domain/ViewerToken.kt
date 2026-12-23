// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

import kotlin.time.Instant

/** What a token says of itself: whose it is, and when AniList stops accepting it. It is no secret. */
open class TokenClaims(val viewerId: Int, val expiresAt: Instant) {

    /** Whether AniList still accepts the token at [now], unless the Viewer revoked it. */
    fun isGoodAt(now: Instant): Boolean = now < expiresAt

    override fun toString(): String = "TokenClaims(viewerId=$viewerId, expiresAt=$expiresAt)"
}

/** A token AniList gave out at a login: the [value] to send, and its claims. */
class ViewerToken(val value: String, viewerId: Int, expiresAt: Instant) : TokenClaims(viewerId, expiresAt) {

    /** Leaves [value] out, so that no log or crash message can hold it. */
    override fun toString(): String = "ViewerToken(viewerId=$viewerId, expiresAt=$expiresAt)"
}
