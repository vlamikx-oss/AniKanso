// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import com.apollographql.apollo.ApolloClient
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.network.AniListThrottle
import dev.vlamikx.anikanso.core.network.NetworkBindings
import dev.vlamikx.anikanso.core.network.NetworkSignals
import dev.vlamikx.anikanso.core.network.SteadyNetwork
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.testing.InMemorySessionFile
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import dev.vlamikx.anikanso.core.testing.ScriptedHttpEngine
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestQuery
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** What AniList's answers do to the Session, and what the app's own client then sends (ADR-0069, ADR-0073). */
class TokenOnTheWireTest {

    private val token = token(viewerId = 7, expiresAt = TestStart + 1.hours)

    /** The app's AniList client over a scripted server, with the token of [store]. */
    private class Wire(scope: TestScope, val store: TokenStore) {
        private val clock = scope.testClock()
        private val dispatchers = TestDispatcherProvider(StandardTestDispatcher(scope.testScheduler))
        private val config = NetworkBindings.provideNetworkConfig(
            BuildInfo(
                debug = false,
                offlineSample = false,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        )

        val engine = ScriptedHttpEngine(clock)
        private val client: ApolloClient = NetworkBindings
            .provideApolloClient(
                config,
                AniListThrottle(clock, dispatchers, SteadyNetwork),
                store,
                NetworkSignals.None,
                dispatchers,
            )
            .newBuilder()
            .httpEngine(engine)
            .build()

        /** The `Authorization` header of each request so far. */
        val authorization: List<String?> get() = engine.requests.map { it.header("Authorization") }

        suspend fun send(label: String): Result<TestQuery.Data> = client.query(TestQuery(label)).executeForData()

        /** Asks AniList whose token [candidate] is, as a login does. */
        suspend fun check(candidate: ViewerToken) = ApolloViewerRemoteDataSource(client).viewerOf(candidate)

        /** Changes a Viewer option on AniList. */
        suspend fun change(option: ViewerOption) = ApolloViewerRemoteDataSource(client).update(option)
    }

    private fun wireTest(test: suspend Wire.(TestScope) -> Unit): TestResult = runTest {
        val file = InMemorySessionFile()
        withTokenStore(file) { store ->
            store.logIn(token).getOrThrow()
            Wire(this, store).test(this)
        }
    }

    @Test
    fun aRefusedTokenLapsesTheSessionAndTheCatalogueLoadsWithoutIt() = wireTest {
        engine.enqueue(ScriptedAnswer.InvalidToken)
        engine.enqueue(ScriptedAnswer())

        val refused = send("refused")
        val catalogue = send("catalogue")

        assertIs<AppError.TokenRefused>(refused.exceptionOrNull())
        assertEquals(TestQuery.Data, catalogue.getOrThrow())
        assertEquals(SessionState.Lapsed(7), store.state.value)
        assertEquals(listOf("Bearer ${token.value}", null), authorization)
    }

    @Test
    fun aRefusalThatArrivesAfterANewLoginChangesNothing() = wireTest { scope ->
        val newer = token(viewerId = 7, expiresAt = TestStart + 2.hours, login = "second")
        engine.enqueue(ScriptedAnswer.InvalidToken.copy(after = 2.minutes))
        engine.enqueue(ScriptedAnswer())
        val refused = scope.async { send("sent with the old token") }
        delay(1.minutes)

        store.logIn(newer).getOrThrow()
        assertIs<AppError.TokenRefused>(refused.await().exceptionOrNull())
        assertEquals(TestQuery.Data, send("next").getOrThrow())

        assertEquals(SessionState.LoggedIn(7), store.state.value)
        assertEquals(listOf("Bearer ${token.value}", "Bearer ${newer.value}"), authorization)
    }

    @Test
    fun aLoginIsCheckedWithItsOwnTokenAndItsRefusalLeavesTheSession() = wireTest {
        val candidate = token(viewerId = 8, expiresAt = TestStart + 2.hours)
        engine.enqueue(ScriptedAnswer(body = """{"data":{"Viewer":{"id":8,"name":"Eight"}}}"""))
        engine.enqueue(ScriptedAnswer.InvalidToken)

        assertEquals(8, check(candidate).getOrThrow().id)
        assertIs<AppError.TokenRefused>(check(candidate).exceptionOrNull())

        assertEquals(List(2) { "Bearer ${candidate.value}" }, authorization)
        assertEquals(token.value, store.current())
    }

    /** An option sent as null would be a change too, and AniList has nothing to change without a token. */
    @Test
    fun aChangedOptionGoesAloneAndOnlyWithTheToken() = wireTest {
        engine.enqueue(ScriptedAnswer(body = """{"data":{"UpdateUser":{"id":7}}}"""))
        assertEquals(7, change(ViewerOption.Scores(ScoreFormat.POINT_5)).getOrThrow())
        assertContains(engine.requests.single().body, """"variables":{"scoreFormat":"POINT_5"}""")

        store.reportRefused(token.value)

        assertIs<AppError.TokenRefused>(change(ViewerOption.Scores(ScoreFormat.POINT_3)).exceptionOrNull())
        assertEquals(listOf<String?>("Bearer ${token.value}"), authorization)
    }

    @Test
    fun a401LeavesTheSessionAsItIs() = wireTest {
        engine.enqueue(ScriptedAnswer(status = 401))
        engine.enqueue(ScriptedAnswer())

        assertIs<AppError.Unauthorized>(send("a 401").exceptionOrNull())
        assertEquals(TestQuery.Data, send("next").getOrThrow())

        assertEquals(SessionState.LoggedIn(7), store.state.value)
        assertEquals(List(2) { "Bearer ${token.value}" }, authorization)
    }

    @Test
    fun noTokenIsSentPastItsExpiry() = wireTest {
        engine.enqueue(ScriptedAnswer())
        delay(1.hours)

        assertEquals(TestQuery.Data, send("catalogue").getOrThrow())

        assertNull(authorization.single())
        assertEquals(SessionState.Lapsed(7), store.state.value)
    }
}
