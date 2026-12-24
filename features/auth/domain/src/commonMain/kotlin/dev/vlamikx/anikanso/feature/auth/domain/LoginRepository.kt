// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

/** Logs a Viewer in and out (ADR-0069). */
interface LoginRepository {

    /** A new login, to open on AniList's page. */
    fun newRequest(): LoginRequest

    /** Whether [text] has the form of an AniList token. It may still have expired, or be refused. */
    fun isToken(text: String): Boolean

    /**
     * Asks AniList whose [token] is and logs them in with it, after which the `Session` says so. A failure is an
     * `AppError`, and nobody is logged in then. It is `AppError.KeyringLocked` when the desktop's keyring wasn't opened.
     *
     * The data of a different Viewer, whose Session lapsed, is deleted first. If they have changes that AniList doesn't,
     * [confirm] asks before that, and returns once the user agrees. Whoever doesn't agree cancels the login, which then
     * changed nothing.
     */
    suspend fun logIn(token: String, confirm: suspend (UnsentChanges) -> Unit): Result<Unit>

    /**
     * Logs in without AniList's page where that's possible, after which the `Session` says so. It tries the desktop's
     * keyring again, for a Session that lapsed because it stayed locked. In the Offline sample it always works.
     */
    suspend fun resume()

    /**
     * Logs the Viewer out and sends nothing: ends what runs for them, and deletes their login and their data from the
     * device. Changes that AniList doesn't have are lost. The Settings stay. Once begun it is finished, even when its
     * caller is cancelled.
     */
    suspend fun logOut()
}

/** The [count] of changes of [storedName] that AniList doesn't have, and that the login of [newName] would delete. */
data class UnsentChanges(val storedName: String, val count: Int, val newName: String)
