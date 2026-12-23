// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import dev.vlamikx.anikanso.feature.auth.domain.sessionAtStart
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/**
 * Keeps the Viewer's token in the session file, and works the Session out from it (ADR-0069). It reads the file once,
 * as soon as it is made, and answers every request for the token from memory after that.
 */
@SingleIn(AppScope::class)
@Inject
internal class TokenStore(
    private val login: SavedLogin,
    storedViewer: StoredViewer,
    private val clock: Clock,
    dispatchers: DispatcherProvider,
) : ViewerSession {

    private val mutableState = MutableStateFlow<SessionState>(SessionState.Guest)
    override val state: StateFlow<SessionState> = mutableState.asStateFlow()

    /** Guards [token], the one to send, and keeps it in step with [state] and the file. */
    private val mutex = Mutex()
    private var token: ViewerToken? = null

    /** The first read. Everything else waits for it. */
    private val start = CoroutineScope(dispatchers.io + SupervisorJob()).launch {
        // A file that can't be read now counts as an empty one, and is left as it is.
        val saved = login.token().onFailure { log.w(it) { "The session file can't be read" } }.getOrNull()
        val now = clock.now()
        token = saved?.takeIf { it.isGoodAt(now) }
        // Only a start without a token needs the database, so a Viewer's first frame never waits for it.
        val storedViewerId = if (saved == null) storedViewer.id() else null
        mutableState.value = sessionAtStart(saved, storedViewerId, now)
    }

    override suspend fun awaitState(): SessionState {
        start.join()
        return state.value
    }

    /**
     * Logs the Viewer of [new] in, in place of whoever was. [prepare] readies what the device keeps for them, once the
     * token is saved and before [state] says they are here. A failure of either is an `AppError`, and nobody is logged in.
     */
    suspend fun logIn(new: ViewerToken, prepare: suspend () -> Unit = {}): Result<Unit> = whenStarted {
        login.save(new).onSuccess {
            runSuspendCatching { prepare() }.onFailure { cause ->
                log.w(cause) { "The device can't keep the new Viewer's data" }
                // The next start would log them in otherwise.
                login.forgetToken().onFailure { log.w(it) { "The unused token couldn't be deleted" } }
                return@whenStarted Result.failure(AppError.Unknown(cause))
            }
            token = new
            mutableState.value = SessionState.LoggedIn(new.viewerId)
        }
    }

    override suspend fun current(): String? = whenStarted {
        token?.takeUnless { it.isGoodAt(clock.now()) }?.let(::lapse)
        token?.value
    }

    override suspend fun reportRefused(token: String) = whenStarted {
        val held = this.token
        if (held?.value == token) {
            lapse(held)
            // If this fails, the next start sends the token once more, and AniList refuses it again.
            login.forgetToken().onFailure { log.w(it) { "The refused token couldn't be deleted" } }
        }
    }

    override suspend fun refresh(): String? = null

    /** Lets go of [held], so that it is never sent again, whatever the clock says later. */
    private fun lapse(held: ViewerToken) {
        token = null
        mutableState.value = SessionState.Lapsed(held.viewerId)
    }

    /** Runs [block] after the first read, alone and to its end: whoever asked may be gone before the file is written. */
    private suspend fun <T> whenStarted(block: suspend () -> T): T {
        start.join()
        return withContext(NonCancellable) { mutex.withLock { block() } }
    }
}

private val log = Logger.withTag("Session")
