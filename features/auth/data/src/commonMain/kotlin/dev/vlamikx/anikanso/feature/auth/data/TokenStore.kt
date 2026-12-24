// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.domain.TokenClaims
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
 * Keeps the Viewer's token as a [SavedLogin], and works the Session out from it (ADR-0069). It reads the session file
 * once, as soon as it is made, and then the keyring, if the token is there. After that it answers from memory.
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

    private val mutableKeptWithoutKeyring = MutableStateFlow(false)
    override val keptWithoutKeyring: StateFlow<Boolean> = mutableKeptWithoutKeyring.asStateFlow()

    /** Guards [token], the one to send, and [unread], and keeps them in step with [state] and what is saved. */
    private val mutex = Mutex()
    private var token: ViewerToken? = null

    /** The claims of a good token that is still to be read from the keyring. */
    private var unread: TokenClaims? = null

    private val scope = CoroutineScope(dispatchers.io + SupervisorJob())

    /** The read of the session file, which the first frame waits for. */
    private val fileRead = scope.launch {
        // A file that can't be read now counts as an empty one, and is left as it is.
        val saved = login.read().onFailure { log.w(it) { "The session file can't be read" } }.getOrNull()
        val now = clock.now()
        // Only a start without a token needs the database, so a Viewer's first frame never waits for it.
        val storedViewerId = if (saved == null) storedViewer.id() else null
        val good = saved?.takeIf { it.isGoodAt(now) }
        if (good is ViewerToken) hold(good, login.placeInFile) else unread = good
        mutableState.value = sessionAtStart(saved, storedViewerId, now)
    }

    /** The first read of the keyring, which may wait for the user to unlock it. Every use of the token waits for it. */
    private val start = scope.launch {
        fileRead.join()
        unread?.let { readKeyring(it) }
    }

    override suspend fun awaitState(): SessionState {
        fileRead.join()
        return state.value
    }

    /**
     * Asks the keyring once more for the token that couldn't be read before. Requests for the token don't wait for the
     * user's answer: until then the Session has lapsed.
     */
    override suspend fun resume() {
        val claims = whenStarted { unread } ?: return
        // The user may leave the screen before answering.
        withContext(NonCancellable) { readKeyring(claims) }
    }

    /** Asks the keyring for the token of [claims], which may wait for the user. They may do something else meanwhile. */
    private suspend fun readKeyring(claims: TokenClaims) {
        val found = login.tokenInKeyring(claims)
        alone {
            when {
                unread === claims -> take(found, claims)

                // They logged out. The keyring was locked then, and may be open now.
                state.value == SessionState.Guest -> login.delete()
            }
        }
    }

    /** As in [resume], no request waits for the answer. */
    override suspend fun unlockKeyring(): Result<Unit> {
        start.join()
        return login.unlockKeyring()
    }

    override suspend fun logIn(new: ViewerToken, prepare: suspend () -> Unit): Result<Unit> = whenStarted {
        login.save(new).map { place ->
            runSuspendCatching { prepare() }.onFailure { cause ->
                log.w(cause) { "The device can't keep the new Viewer's data" }
                // The next start would log them in otherwise.
                login.forgetToken().onFailure { log.w(it) { "The unused token couldn't be deleted" } }
                return@whenStarted Result.failure(AppError.Unknown(cause))
            }
            unread = null
            hold(new, place)
            mutableState.value = SessionState.LoggedIn(new.viewerId)
        }
    }

    // Neither part of a logout waits for the first read of the keyring, which may be waiting for the user.

    override suspend fun becomeGuest() = alone {
        token = null
        unread = null
        mutableKeptWithoutKeyring.value = false
        mutableState.value = SessionState.Guest
    }

    override suspend fun deleteLogin(): Result<Unit> = alone { login.delete() }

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

    /** Takes the token [found] in the keyring for [claims]. Without one the Session has lapsed, and nothing saved changes. */
    private fun take(found: ViewerToken?, claims: TokenClaims) {
        if (found != null && found.isGoodAt(clock.now())) {
            unread = null
            hold(found, TokenPlace.Keyring)
            mutableState.value = SessionState.LoggedIn(found.viewerId)
        } else {
            lapse(claims)
        }
    }

    private fun hold(good: ViewerToken, place: TokenPlace) {
        token = good
        mutableKeptWithoutKeyring.value = place == TokenPlace.FileForWantOfKeyring
    }

    /** Lets go of the token with [claims], so that it is never sent again, whatever the clock says later. */
    private fun lapse(claims: TokenClaims) {
        token = null
        mutableKeptWithoutKeyring.value = false
        mutableState.value = SessionState.Lapsed(claims.viewerId)
    }

    /** Runs [block] after the first reads, [alone]. */
    private suspend fun <T> whenStarted(block: suspend () -> T): T {
        start.join()
        return alone(block)
    }

    /**
     * Runs [block] once the file has been read, with nothing else at the same time, and to its end: whoever asked may be
     * gone before the file is written.
     */
    private suspend fun <T> alone(block: suspend () -> T): T {
        fileRead.join()
        return withContext(NonCancellable) { mutex.withLock { block() } }
    }
}

private val log = Logger.withTag("Session")
