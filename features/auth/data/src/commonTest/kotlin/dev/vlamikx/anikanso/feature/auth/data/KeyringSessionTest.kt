// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.InMemorySessionFile
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

/** The desktop's Session, whose token is in a keyring (ADR-0069). */
@OptIn(ExperimentalCoroutinesApi::class)
class KeyringSessionTest {

    private val file = InMemorySessionFile()
    private val keyring = FakeKeyring()
    private val good = token(viewerId = 7, expiresAt = TestStart + 1.hours)

    private val claimsAlone = preferencesOf(
        intPreferencesKey("viewerId") to 7,
        longPreferencesKey("expiresAt") to good.expiresAt.epochSeconds,
    )

    private suspend fun <T> TestScope.start(block: suspend (TokenStore) -> T): T =
        withTokenStore(file, keyring = keyring, block = block)

    private suspend fun saved(): Preferences = file.withStore { it.read().getOrThrow() }

    @Test
    fun theTokenIsInTheKeyringAndItsClaimsInTheFile() = runTest {
        start { store ->
            store.logIn(good).getOrThrow()

            assertEquals(good.value, store.current())
            assertFalse(store.keptWithoutKeyring.value)
        }

        assertEquals(good.value, keyring.token)
        assertEquals(claimsAlone, saved())
        assertEquals(good.value, start { it.current() }, "after a restart")
    }

    @Test
    fun theFirstFrameDoesNotWaitForTheKeyringAndTheTokenDoes() = runTest {
        start { it.logIn(good).getOrThrow() }
        val prompt = CompletableDeferred<Unit>().also { keyring.prompt = it }

        start { store ->
            assertEquals(SessionState.LoggedIn(7), store.awaitState())
            val request = async { store.current() }
            runCurrent()
            assertFalse(request.isCompleted)

            prompt.complete(Unit)

            assertEquals(good.value, request.await())
            assertEquals(SessionState.LoggedIn(7), store.state.value)
        }
    }

    @Test
    fun aLogoutDoesNotWaitForThePromptAndItsLateAnswerLogsNobodyIn() = runTest {
        start { it.logIn(good).getOrThrow() }
        val prompt = CompletableDeferred<Unit>().also { keyring.prompt = it }
        keyring.condition = FakeKeyring.Condition.Locked

        start { store ->
            assertEquals(SessionState.LoggedIn(7), store.awaitState())
            val logout = async {
                store.becomeGuest()
                store.deleteLogin().getOrThrow()
            }
            runCurrent()
            assertTrue(logout.isCompleted)
            assertEquals(SessionState.Guest, store.state.value)
            assertEquals(good.value, keyring.token, "it is locked")

            keyring.condition = FakeKeyring.Condition.Open
            prompt.complete(Unit)

            assertNull(store.current())
            assertEquals(SessionState.Guest, store.state.value)
            assertNull(keyring.token)
        }
    }

    @Test
    fun aDismissedPromptLapsesTheSessionAndWritesNothing() = runTest {
        start { it.logIn(good).getOrThrow() }
        keyring.condition = FakeKeyring.Condition.Locked

        start { store ->
            assertNull(store.current())
            assertEquals(SessionState.Lapsed(7), store.state.value)

            store.resume()
            assertEquals(SessionState.Lapsed(7), store.state.value, "dismissed again")
        }
        assertEquals(claimsAlone, saved())

        start { store ->
            assertNull(store.current())
            keyring.condition = FakeKeyring.Condition.Open
            store.resume()
            assertEquals(SessionState.LoggedIn(7), store.state.value)
            assertEquals(good.value, store.current())
        }
    }

    @Test
    fun aPromptAfterTheStartHoldsUpNoRequest() = runTest {
        start { it.logIn(good).getOrThrow() }
        keyring.condition = FakeKeyring.Condition.Locked

        start { store ->
            assertNull(store.current())
            val prompt = CompletableDeferred<Unit>().also { keyring.prompt = it }
            val waiting = listOf(async { store.resume() }, async { store.unlockKeyring() })
            runCurrent()

            val request = async { store.current() }
            runCurrent()
            val answered = request.isCompleted
            prompt.complete(Unit)
            waiting.awaitAll()

            assertTrue(answered, "the Catalogue loads without a token")
        }
    }

    @Test
    fun aKeyringThatLostTheTokenLapsesTheSession() = runTest {
        start { it.logIn(good).getOrThrow() }
        for (other in listOf(null, "not a token", token(viewerId = 8, expiresAt = TestStart + 1.hours).value)) {
            keyring.token = other

            start { store ->
                assertNull(store.current(), "$other")
                assertEquals(SessionState.Lapsed(7), store.state.value, "$other")
            }
        }
    }

    @Test
    fun anExpiredTokenIsNotWorthAPrompt() = runTest {
        val clock = testClock()
        start { it.logIn(good).getOrThrow() }
        keyring.prompt = CompletableDeferred()
        delay(1.hours)

        withTokenStore(file, clock = clock, keyring = keyring) { store ->
            assertNull(store.current())
            assertEquals(SessionState.Lapsed(7), store.state.value)
        }
    }

    @Test
    fun withoutAKeyringTheTokenIsInTheFileAndTheSessionSaysSo() = runTest {
        keyring.condition = FakeKeyring.Condition.Missing
        start { store ->
            store.logIn(good).getOrThrow()

            assertTrue(store.keptWithoutKeyring.value)
        }
        assertEquals(good.value, saved()[stringPreferencesKey("token")])
        start { store ->
            store.awaitState()
            assertTrue(store.keptWithoutKeyring.value, "after a restart")
            assertEquals(good.value, store.current())

            store.reportRefused(good.value)

            assertFalse(store.keptWithoutKeyring.value, "there is no token to keep")
        }
    }

    @Test
    fun aLoginOnceThereIsAKeyringTakesTheTokenOutOfTheFile() = runTest {
        keyring.condition = FakeKeyring.Condition.Missing
        start { it.logIn(good).getOrThrow() }
        keyring.condition = FakeKeyring.Condition.Open

        start { store ->
            store.logIn(good).getOrThrow()

            assertFalse(store.keptWithoutKeyring.value)
        }

        assertEquals(claimsAlone, saved())
    }

    @Test
    fun aKeyringThatStaysLockedKeepsNoLogin() = runTest {
        keyring.condition = FakeKeyring.Condition.Locked

        start { store ->
            assertIs<AppError.KeyringLocked>(store.logIn(good).exceptionOrNull())

            assertEquals(SessionState.Guest, store.state.value)
            assertNull(store.current())
        }

        assertEquals(preferencesOf(), saved())
        assertNull(keyring.token)
    }

    @Test
    fun aRefusedTokenLeavesTheKeyringToo() = runTest {
        start { store ->
            store.logIn(good).getOrThrow()

            store.reportRefused(good.value)

            assertEquals(SessionState.Lapsed(7), store.state.value)
        }

        assertNull(keyring.token)
        assertEquals(preferencesOf(intPreferencesKey("viewerId") to 7), saved())
    }

    @Test
    fun aLoginTheDeviceCannotPrepareForLeavesNothingInTheKeyring() = runTest {
        start { it.logIn(good) { error("The disk is full") } }

        assertNull(keyring.token)
    }
}
