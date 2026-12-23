// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.mapFailure
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.feature.auth.domain.LoginRepository
import dev.vlamikx.anikanso.feature.auth.domain.LoginRequest
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Checks a new token with AniList before the [TokenStore] takes it (ADR-0069). */
@ContributesBinding(AppScope::class)
@Inject
internal class LoginRepositoryImpl(
    private val buildInfo: BuildInfo,
    private val remote: ViewerRemoteDataSource,
    private val tokens: TokenStore,
    private val database: AppDatabase,
    private val clock: Clock,
) : LoginRepository {

    // `Uuid` is experimental. A random one comes from the platform's secure random numbers.
    @OptIn(ExperimentalUuidApi::class)
    override fun newRequest(): LoginRequest =
        LoginRequest(buildInfo.aniListClientId, state = Uuid.random().toHexString())

    override fun isToken(text: String): Boolean = viewerTokenOf(text) != null

    override suspend fun retryKeyring() = tokens.retryKeyring()

    override suspend fun logIn(token: String): Result<Unit> {
        // One that has expired by this device's clock would lapse at once.
        val candidate = viewerTokenOf(token)?.takeIf { it.isGoodAt(clock.now()) }
            ?: return Result.failure(AppError.TokenRefused())
        val viewer = remote.viewerOf(candidate).getOrElse { return Result.failure(it) }
        if (viewer.id != candidate.viewerId) return Result.failure(AppError.Unknown())
        // Before anything is deleted for a login that can't finish.
        tokens.unlockKeyring().onFailure { return Result.failure(it) }
        // Before the token is saved: if the app dies in between, the next start must not show the new Viewer what was left.
        return runSuspendCatching { clearFor(viewer) }
            .mapFailure { AppError.Unknown(it) }
            .fold(
                onSuccess = { tokens.logIn(candidate) { database.viewerWriteDao().replace(viewer) } },
                onFailure = { Result.failure(it) },
            )
    }

    /**
     * Deletes what the device has from before the login: a Guest's paged lists, which lack adult media, and everything
     * of another Viewer, whose Session has lapsed. If the login fails after all, both can be fetched again.
     */
    private suspend fun clearFor(viewer: ViewerEntity) {
        val storedId = database.viewerDao().id()
        if (storedId != null && storedId != viewer.id) database.sessionDataDao().wipe()
        database.sessionDataDao().resetLists()
    }
}
