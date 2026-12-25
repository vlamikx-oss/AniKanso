// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.datastore.SessionStore
import dev.vlamikx.anikanso.feature.auth.domain.TokenClaims
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import dev.zacsweers.metro.Inject
import kotlin.time.Instant

// The names are in the session file of every installed app, so changing one logs the Viewer out.
private val Token = stringPreferencesKey("token")
private val ViewerId = intPreferencesKey("viewerId")
private val ExpiresAt = longPreferencesKey("expiresAt")

/**
 * The saved login: the token in the [keyring] and its claims in the session file, or all of it in the file where there is
 * no keyring. Every failure is an `AppError`.
 */
@Inject
internal class SavedLogin(private val store: SessionStore, private val keyring: Keyring) {

    /**
     * What the session file says, without asking the keyring. Null when nobody's login is saved. It is a [ViewerToken] when
     * the token is in the file too, and otherwise [tokenInKeyring] has it.
     */
    suspend fun read(): Result<TokenClaims?> = store.read().map { saved ->
        val value = saved[Token]
        val viewerId = saved[ViewerId]
        val expiresAt = saved[ExpiresAt]?.let(Instant::fromEpochSeconds)
        when {
            viewerId == null || expiresAt == null -> null
            value == null -> TokenClaims(viewerId, expiresAt)
            else -> ViewerToken(value, viewerId, expiresAt)
        }
    }

    /** The token that [claims] are of, which may ask the user to unlock the keyring. Null when it can't be had. */
    suspend fun tokenInKeyring(claims: TokenClaims): ViewerToken? = (keyring.read() as? KeyringAnswer.Opened)?.value
        ?.let(::viewerTokenOf)
        ?.takeIf { it.viewerId == claims.viewerId }

    /** Where a token in the session file is. */
    val placeInFile: TokenPlace get() = if (keyring.isExpected) TokenPlace.FileForWantOfKeyring else TokenPlace.File

    /** Opens the keyring, so that [save] won't fail for want of it. `AppError.KeyringLocked` when it stays locked. */
    suspend fun unlockKeyring(): Result<Unit> = when (keyring.unlock()) {
        KeyringAnswer.Locked -> Result.failure(AppError.KeyringLocked())
        is KeyringAnswer.Opened, KeyringAnswer.Missing -> Result.success(Unit)
    }

    /**
     * Saves [token] in place of any earlier one, and says where. Nothing is saved while the keyring stays locked, which
     * is an `AppError.KeyringLocked`.
     */
    suspend fun save(token: ViewerToken): Result<TokenPlace> {
        val place = when (keyring.store(token.value)) {
            is KeyringAnswer.Opened -> TokenPlace.Keyring
            KeyringAnswer.Missing -> placeInFile
            KeyringAnswer.Locked -> return Result.failure(AppError.KeyringLocked())
        }
        return store.edit { saved ->
            if (place == TokenPlace.Keyring) saved -= Token else saved[Token] = token.value
            saved[ViewerId] = token.viewerId
            saved[ExpiresAt] = token.expiresAt.epochSeconds
        }.map { place }.onFailure { if (place == TokenPlace.Keyring) keyring.delete() }
    }

    /** Deletes the token and whose it was. The key that encrypted them stays, for the next login. */
    suspend fun delete(): Result<Unit> = store.edit { saved ->
        saved -= Token
        saved -= ViewerId
        saved -= ExpiresAt
    }.also { keyring.delete() }

    /** Deletes the token and keeps the Viewer's id. Without the file's word the keyring is never asked again. */
    suspend fun forgetToken(): Result<Unit> = store.edit { saved ->
        saved -= Token
        saved -= ExpiresAt
    }.also { keyring.delete() }
}

/** Where a token is kept. */
internal enum class TokenPlace {
    Keyring,

    /** The session file, which is where this platform keeps it. */
    File,

    /** The session file, because the desktop has no keyring. */
    FileForWantOfKeyring,
}
