// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.network.TokenSource
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding

/**
 * The Session and the token behind it. One object is both, so a refused token and a lapsed Session never disagree.
 * [LoginRepositoryImpl] logs in and out through it.
 */
internal interface ViewerSession :
    Session,
    TokenSource {

    /** Goes on with a login that is there after all, if one is. `LoginRepository.resume` says when. */
    suspend fun resume()

    /** Makes sure that [logIn] can keep a token. `AppError.KeyringLocked` when the keyring stays locked. */
    suspend fun unlockKeyring(): Result<Unit>

    /**
     * Logs the Viewer of [new] in, in place of whoever was. [prepare] readies what the device keeps for them, once the
     * token is saved and before [state] says they are here. A failure of either is an `AppError`, and nobody is logged in.
     */
    suspend fun logIn(new: ViewerToken, prepare: suspend () -> Unit = {}): Result<Unit>

    /** Makes the Viewer a Guest. Their token is never sent again, and [deleteLogin] deletes it. */
    suspend fun becomeGuest()

    /** Deletes the saved login of a Viewer who became a Guest. A failure is an `AppError`. */
    suspend fun deleteLogin(): Result<Unit>
}

/** The [ViewerSession] of this build: the sample one in the Offline sample, else the [TokenStore] (ADR-0070). */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<Session>())
@ContributesBinding(AppScope::class, binding = binding<TokenSource>())
@ContributesBinding(AppScope::class, binding = binding<ViewerSession>())
@Inject
internal class BoundViewerSession(buildInfo: BuildInfo, stored: () -> TokenStore, sample: () -> SampleSession) :
    ViewerSession by if (buildInfo.offlineSample) sample() else stored()
