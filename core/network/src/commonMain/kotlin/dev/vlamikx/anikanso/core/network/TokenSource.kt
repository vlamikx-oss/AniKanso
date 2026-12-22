// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

/** Where the network code gets the Viewer's AniList token, without knowing how it is stored (ADR-0069). */
interface TokenSource {
    /**
     * The token to send now. Null for a Guest, once the token has expired, and once it was [reported refused]
     * [reportRefused].
     */
    suspend fun current(): String?

    /**
     * Records that AniList refused [token], so that [current] never gives it out again. A report about a token that
     * has been replaced since changes nothing.
     */
    suspend fun reportRefused(token: String)

    /** Always null: AniList has no refresh tokens, so only a new login gives a new token. */
    suspend fun refresh(): String?
}
