// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

/** Logs a Viewer in (ADR-0069). */
interface LoginRepository {

    /** A new login, to open on AniList's page. */
    fun newRequest(): LoginRequest

    /**
     * Asks AniList whose [token] is and logs them in with it, after which the `Session` says so. A failure is an
     * `AppError`, and nobody is logged in then.
     */
    suspend fun logIn(token: String): Result<Unit>
}
