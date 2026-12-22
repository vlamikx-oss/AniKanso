// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.testing.InMemorySessionFile
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlin.io.encoding.Base64
import kotlin.time.Clock
import kotlin.time.Instant

/** A token as AniList signs them, with [payload] for its claims. */
internal fun jwt(payload: String): String =
    "header.${Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(payload.encodeToByteArray())}.signature"

/** The token of [viewerId]'s login. A different [login] of the same Viewer is a different token. */
internal fun token(viewerId: Int, expiresAt: Instant, login: String = "first"): ViewerToken =
    checkNotNull(viewerTokenOf(jwt("""{"jti":"$login","sub":"$viewerId","exp":${expiresAt.epochSeconds}}""")))

/**
 * Starts the app on [file] and runs [block] with its [TokenStore]. Without [storedViewer], the Viewer with data on the
 * device is the one the file names, as in the app.
 */
internal suspend fun <T> TestScope.withTokenStore(
    file: InMemorySessionFile,
    storedViewer: StoredViewer? = null,
    clock: Clock = testClock(),
    block: suspend (TokenStore) -> T,
): T = file.withStore { store ->
    val login = SavedLogin(store)
    val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
    block(TokenStore(login, storedViewer ?: SessionFileViewer(login), clock, dispatchers))
}
