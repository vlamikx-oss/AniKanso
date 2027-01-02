// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.core.common.mapFailure
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.feature.auth.domain.LoginRepository
import dev.vlamikx.anikanso.feature.auth.domain.LoginRequest
import dev.vlamikx.anikanso.feature.auth.domain.OthersPendingEdits
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Checks a new token with AniList before the [session] takes it, and ends a login (ADR-0069). */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class LoginRepositoryImpl(
    private val buildInfo: BuildInfo,
    private val remote: ViewerRemoteDataSource,
    private val session: ViewerSession,
    private val database: AppDatabase,
    private val viewerWork: () -> Set<ViewerWork>,
    private val clock: Clock,
) : LoginRepository {

    /** Keeps a login from storing anything until a logout has deleted everything. */
    private val mutex = Mutex()

    // `Uuid` is experimental. A random one comes from the platform's secure random numbers.
    @OptIn(ExperimentalUuidApi::class)
    override fun newRequest(): LoginRequest =
        LoginRequest(buildInfo.aniListClientId, state = Uuid.random().toHexString())

    override fun isToken(text: String): Boolean = viewerTokenOf(text) != null

    override suspend fun resume() {
        // Only waits for a logout: the keyring's prompt may stay open for long, and mustn't hold one up.
        mutex.withLock { }
        session.resume()
    }

    override suspend fun logIn(token: String, confirm: suspend (OthersPendingEdits) -> Unit): Result<Unit> {
        // One that has expired by this device's clock would lapse at once.
        val candidate = viewerTokenOf(token)?.takeIf { it.isGoodAt(clock.now()) }
            ?: return Result.failure(AppError.TokenRefused())
        val viewer = remote.viewerOf(candidate).getOrElse { return Result.failure(it) }
        if (viewer.id != candidate.viewerId) return Result.failure(AppError.Unknown())
        runSuspendCatching { pendingEditsLostTo(viewer) }
            .getOrElse { return Result.failure(AppError.Unknown(it)) }
            ?.let { confirm(it) }
        // Before anything is deleted for a login that can't finish.
        session.unlockKeyring().onFailure { return Result.failure(it) }
        // Whoever asked may leave now, and the app must not be left between two Viewers.
        return withContext(NonCancellable) { mutex.withLock { finish(candidate, viewer) } }
    }

    private suspend fun finish(candidate: ViewerToken, viewer: ViewerEntity): Result<Unit> =
        // Before the token is saved: if the app dies in between, the next start must not show the new Viewer what was left.
        runSuspendCatching { clearFor(viewer) }
            .mapFailure { AppError.Unknown(it) }
            .fold(
                onSuccess = {
                    session.logIn(candidate) {
                        database.viewerWriteDao().replace(viewer)
                        viewerWork().forEach { it.prepareLogin() }
                    }
                },
                onFailure = { Result.failure(it) },
            )

    override suspend fun logOut() = withContext(NonCancellable) {
        mutex.withLock {
            session.becomeGuest()
            // Whatever fails, the rest is still done. The user is a Guest already.
            viewerWork().forEach { attempt { it.cancelRunning() } }
            attempt { session.deleteLogin().getOrThrow() }
            viewerWork().forEach { attempt { it.stopScheduled() } }
            attempt { database.sessionDataDao().wipe() }
            viewerWork().forEach { attempt { it.clearShown() } }
        }
    }

    private suspend fun attempt(step: suspend () -> Unit) {
        runSuspendCatching { step() }.onFailure { log.e(it) { "A step of the logout failed" } }
    }

    /** What a login of [viewer] would lose of a different Viewer, whose Session has lapsed. Null when that is nothing. */
    private suspend fun pendingEditsLostTo(viewer: ViewerEntity): OthersPendingEdits? {
        val stored = database.viewerDao().viewer().first()?.takeIf { it.id != viewer.id } ?: return null
        val count = database.libraryDao().pendingEdits().first().count
        return if (count == 0) null else OthersPendingEdits(stored.name, count, viewer.name)
    }

    /**
     * Deletes what the device has from before the login: a Guest's paged lists, which lack adult media, and everything
     * of another Viewer, whose Session has lapsed. If the login fails after all, both can be fetched again.
     */
    private suspend fun clearFor(viewer: ViewerEntity) {
        val storedId = database.viewerDao().id()
        if (storedId != null && storedId != viewer.id) {
            viewerWork().forEach { it.cancelRunning() }
            viewerWork().forEach { it.stopScheduled() }
            database.sessionDataDao().wipe()
            viewerWork().forEach { it.clearShown() }
        }
        database.sessionDataDao().resetLists()
    }
}

private val log = Logger.withTag("Login")
