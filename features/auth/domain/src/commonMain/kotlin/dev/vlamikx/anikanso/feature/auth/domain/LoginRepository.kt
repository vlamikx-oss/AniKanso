// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

/** Logs a Viewer in (ADR-0069). */
interface LoginRepository {

    /** A new login, to open on AniList's page. */
    fun newRequest(): LoginRequest

    /** Whether [text] has the form of an AniList token. It may still have expired, or be refused. */
    fun isToken(text: String): Boolean

    /**
     * Asks AniList whose [token] is and logs them in with it, after which the `Session` says so. A failure is an
     * `AppError`, and nobody is logged in then. It is `AppError.KeyringLocked` when the desktop's keyring wasn't opened.
     */
    suspend fun logIn(token: String): Result<Unit>

    /**
     * Tries the desktop's keyring again, for a Session that lapsed because it stayed locked. If the token is there after
     * all, the `Session` says they are logged in.
     */
    suspend fun retryKeyring()
}
