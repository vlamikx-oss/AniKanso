// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.vlamikx.anikanso.core.datastore.SessionStore
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import dev.zacsweers.metro.Inject
import kotlin.time.Instant

// The names are in the session file of every installed app, so changing one logs the Viewer out.
private val Token = stringPreferencesKey("token")
private val ViewerId = intPreferencesKey("viewerId")
private val ExpiresAt = longPreferencesKey("expiresAt")

/** The login in the session file. Every failure is an `AppError`. */
@Inject
internal class SavedLogin(private val store: SessionStore) {

    /** The saved token, or null when there is none. */
    suspend fun token(): Result<ViewerToken?> = store.read().map { saved ->
        val value = saved[Token]
        val viewerId = saved[ViewerId]
        val expiresAt = saved[ExpiresAt]
        if (value == null || viewerId == null || expiresAt == null) {
            null
        } else {
            ViewerToken(value, viewerId, Instant.fromEpochSeconds(expiresAt))
        }
    }

    /** Whose login this is or, after [forgetToken], was. */
    suspend fun viewerId(): Result<Int?> = store.read().map { it[ViewerId] }

    /** Saves [token] in place of any earlier one. */
    suspend fun save(token: ViewerToken): Result<Unit> = store.edit { saved ->
        saved[Token] = token.value
        saved[ViewerId] = token.viewerId
        saved[ExpiresAt] = token.expiresAt.epochSeconds
    }

    /** Deletes the token and keeps the Viewer's id. */
    suspend fun forgetToken(): Result<Unit> = store.edit { saved ->
        saved -= Token
        saved -= ExpiresAt
    }
}
