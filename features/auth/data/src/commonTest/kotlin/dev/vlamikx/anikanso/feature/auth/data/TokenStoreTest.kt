// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.InMemorySessionFile
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** What the Session is after each start, and what changes it (ADR-0069). */
class TokenStoreTest {

    private val file = InMemorySessionFile()

    /** One start: what the session file holds, whose data is on the device, and the Session that comes of it. */
    private class Start(
        val name: String,
        val saved: ViewerToken? = null,
        val garbled: Boolean = false,
        val storedViewerId: Int? = null,
        val session: SessionState,
        val sendsToken: Boolean = false,
    )

    private val good = token(viewerId = 7, expiresAt = TestStart + 1.hours)
    private val expired = token(viewerId = 7, expiresAt = TestStart)

    private val starts = listOf(
        Start("a new install", session = SessionState.Guest),
        Start("a good token", saved = good, session = SessionState.LoggedIn(7), sendsToken = true),
        Start("an expired token", saved = expired, session = SessionState.Lapsed(7)),
        Start("no token, a Viewer's data", storedViewerId = 7, session = SessionState.Lapsed(7)),
        Start("an unreadable file", saved = good, garbled = true, session = SessionState.Guest),
        Start(
            "an unreadable file, a Viewer's data",
            saved = good,
            garbled = true,
            storedViewerId = 7,
            session = SessionState.Lapsed(7),
        ),
    )

    @Test
    fun eachStartWorksTheSessionOut() = runTest {
        for (start in starts) check(start)
    }

    private suspend fun TestScope.check(start: Start) {
        val file = InMemorySessionFile()
        start.saved?.let { token -> withTokenStore(file) { it.logIn(token).getOrThrow() } }
        if (start.garbled) file.garble()

        withTokenStore(file, storedViewer = { start.storedViewerId }) { store ->
            assertEquals(start.session, store.awaitState(), start.name)
            assertEquals(start.session, store.state.value, start.name)
            assertEquals(start.saved?.value.takeIf { start.sendsToken }, store.current(), start.name)
        }
    }

    @Test
    fun aViewerCanLogInAgainAfterTheFileWasUnreadable() = runTest {
        withTokenStore(file) { it.logIn(good).getOrThrow() }
        file.garble()
        withTokenStore(file) { it.logIn(good).getOrThrow() }

        assertEquals(SessionState.LoggedIn(7), withTokenStore(file) { it.awaitState() })
    }

    @Test
    fun theFileKeepsTheLoginUnderTheNamesEveryInstalledAppHas() = runTest {
        withTokenStore(file) { it.logIn(good).getOrThrow() }

        val saved = file.withStore { it.read().getOrThrow() }

        assertEquals(
            preferencesOf(
                stringPreferencesKey("token") to good.value,
                intPreferencesKey("viewerId") to 7,
                longPreferencesKey("expiresAt") to good.expiresAt.epochSeconds,
            ),
            saved,
        )
    }

    @Test
    fun aRefusedTokenIsDeletedAndTheViewersIdIsKept() = runTest {
        withTokenStore(file) { store ->
            store.logIn(good).getOrThrow()

            store.reportRefused(good.value)

            assertEquals(SessionState.Lapsed(7), store.state.value)
            assertNull(store.current())
        }
        assertEquals(
            preferencesOf(intPreferencesKey("viewerId") to 7),
            file.withStore { it.read().getOrThrow() },
        )
        withDatabase { database ->
            database.viewerWriteDao().replace(viewer(id = 7))
            val session = withTokenStore(file, DatabaseViewer(database)) { it.awaitState() }
            assertEquals(SessionState.Lapsed(7), session, "after a restart")
        }
    }

    @Test
    fun withoutATokenTheViewerRowDecidesWhoseSessionLapsed() = runTest {
        withDatabase { database ->
            assertEquals(SessionState.Guest, withTokenStore(file, DatabaseViewer(database)) { it.awaitState() })

            database.viewerWriteDao().replace(viewer(id = 7))

            assertEquals(SessionState.Lapsed(7), withTokenStore(file, DatabaseViewer(database)) { it.awaitState() })
        }
    }

    @Test
    fun aReportAboutAReplacedTokenChangesNothing() = runTest {
        val newer = token(viewerId = 7, expiresAt = TestStart + 365.days, login = "second")
        withTokenStore(file) { store ->
            store.logIn(good).getOrThrow()
            store.logIn(newer).getOrThrow()

            store.reportRefused(good.value)

            assertEquals(SessionState.LoggedIn(7), store.state.value)
            assertEquals(newer.value, store.current())
        }
        assertEquals(newer.value, withTokenStore(file) { it.current() }, "after a restart")
    }

    @Test
    fun aTokenIsNotGivenOutFromItsExpiryOn() = runTest {
        withTokenStore(file) { store ->
            store.logIn(good).getOrThrow()
            assertEquals(good.value, store.current())

            delay(1.hours)

            assertNull(store.current())
            assertEquals(SessionState.Lapsed(7), store.state.value)
        }
    }

    @Test
    fun aLapsedSessionDoesNotSendItsTokenWhenTheClockIsSetBack() = runTest {
        val clock = SettableClock(TestStart)
        withTokenStore(file, clock = clock) { store ->
            store.logIn(good).getOrThrow()
            clock.now = good.expiresAt
            assertNull(store.current())

            clock.now = TestStart

            assertNull(store.current())
            assertEquals(SessionState.Lapsed(7), store.state.value)
        }
        clock.now = good.expiresAt
        withTokenStore(file, clock = clock) { store ->
            assertEquals(SessionState.Lapsed(7), store.awaitState())

            clock.now = TestStart

            assertNull(store.current(), "after a start past the expiry")
        }
    }

    @Test
    fun aLoginTheDeviceCannotPrepareForLogsNobodyIn() = runTest {
        withTokenStore(file) { store ->
            val login = store.logIn(good) { error("The disk is full") }

            assertIs<AppError.Unknown>(login.exceptionOrNull())
            assertEquals(SessionState.Guest, store.state.value)
            assertNull(store.current())
        }
        assertEquals(SessionState.Guest, withTokenStore(file) { it.awaitState() }, "after a restart")
    }

    @Test
    fun theSessionStartsOnceTheDeviceIsPrepared() = runTest {
        withTokenStore(file) { store ->
            store.logIn(good) { assertEquals(SessionState.Guest, store.state.value) }.getOrThrow()

            assertEquals(SessionState.LoggedIn(7), store.state.value)
        }
    }

    @Test
    fun thereIsNoTokenToRefreshTo() = runTest {
        withTokenStore(file) { store ->
            store.logIn(good).getOrThrow()

            assertNull(store.refresh())
        }
    }
}

/** The device's clock, which its owner can set. */
private class SettableClock(var now: Instant) : Clock {
    override fun now(): Instant = now
}
