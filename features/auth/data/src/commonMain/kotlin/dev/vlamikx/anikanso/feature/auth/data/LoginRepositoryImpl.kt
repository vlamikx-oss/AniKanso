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
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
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

    override suspend fun logIn(token: String): Result<Unit> {
        // One that has expired by this device's clock would lapse at once.
        val candidate = viewerTokenOf(token)?.takeIf { it.isGoodAt(clock.now()) }
            ?: return Result.failure(AppError.TokenRefused())
        val viewer = remote.viewerOf(candidate).getOrElse { return Result.failure(it) }
        if (viewer.id != candidate.viewerId) return Result.failure(AppError.Unknown())
        return runSuspendCatching { wipeUnlessOf(viewer) }
            .mapFailure { AppError.Unknown(it) }
            .fold(onSuccess = { store(candidate, viewer) }, onFailure = { Result.failure(it) })
    }

    /** Only a lapsed Session has left someone's data here. Nobody else may see it, or have it mixed with their own. */
    private suspend fun wipeUnlessOf(viewer: ViewerEntity) {
        val storedId = database.viewerDao().id()
        if (storedId != null && storedId != viewer.id) database.sessionDataDao().wipe()
    }

    private suspend fun store(token: ViewerToken, viewer: ViewerEntity): Result<Unit> = tokens.logIn(token) {
        database.viewerWriteDao().replace(viewer)
        database.sessionDataDao().resetLists()
    }
}
