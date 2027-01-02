// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.ApolloCall
import com.apollographql.apollo.api.Operation
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.testing.ScriptedHttpEngine
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestMutation
import dev.vlamikx.anikanso.core.testing.TestQuery
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The real AniList client on the virtual time of [scope], over a scripted server at [url]. */
internal class NetworkTest(
    val scope: TestScope,
    clock: Clock,
    url: String = "https://graphql.anilist.co",
    offlineSample: Boolean = false,
    reports: ConnectionReports = IgnoredReports,
) {
    private val dispatcher = StandardTestDispatcher(scope.testScheduler)

    val engine = ScriptedHttpEngine(clock)
    val network = FakeNetworkChanges()
    val throttle = AniListThrottle(clock, TestDispatcherProvider(dispatcher), network)
    val tokens = FakeTokenSource()
    private val config = NetworkConfig(
        graphQlUrl = url,
        animeThemesUrl = "https://graphql.animethemes.moe",
        userAgent = "AniKanso/0.1.0",
        timeout = 30.seconds,
        maxRetries = 0,
        retryDelay = 1.seconds,
        logRequests = false,
        offlineSample = offlineSample,
    )
    private val signals = NetworkSignals(reports, network)
    private val client = createApolloClient(config, throttle, tokens, signals, dispatcher, engine)

    /** The real AnimeThemes.moe client, over a scripted server of its own. */
    val animeThemesEngine = ScriptedHttpEngine(clock)
    private val animeThemes =
        createAnimeThemesClient(
            config,
            AnimeThemesLimiter(clock, network),
            signals,
            dispatcher,
            animeThemesEngine,
        )

    /** Which requests reached the server, in order, by the label they were sent with. */
    val sentLabels: List<String> get() = engine.labels

    /** When each request reached the server, counted from the start of the test. */
    val sentAfter: List<Duration> get() = engine.sentAfter

    /** Sends a query. The result is what a remote data source would get. */
    fun send(label: String, lane: Lane? = Lane.Now): Deferred<Result<Operation.Data>> =
        send(client.query(TestQuery(label)), lane)

    /** Sends a query to AnimeThemes.moe. */
    fun sendToAnimeThemes(label: String): Deferred<Result<Operation.Data>> =
        send(animeThemes.query(TestQuery(label)), lane = null)

    /** Sends a query with [token], as a login does before anyone is logged in with it. */
    fun sendWithCandidate(token: String, label: String): Deferred<Result<Operation.Data>> =
        send(client.query(TestQuery(label)).withCandidateToken(token), Lane.Now)

    /** Sends a query that only the Viewer may send. */
    fun sendAsViewer(label: String): Deferred<Result<Operation.Data>> =
        send(client.query(TestQuery(label)).asViewer(), Lane.Now)

    fun sendMutation(label: String): Deferred<Result<Operation.Data>> =
        send(client.mutation(TestMutation(label)), Lane.Now)

    private fun <D : Operation.Data> send(call: ApolloCall<D>, lane: Lane?): Deferred<Result<D>> = scope.async {
        (if (lane == null) call else call.inLane(lane)).executeForData()
    }
}

internal fun networkTest(
    url: String = "https://graphql.anilist.co",
    offlineSample: Boolean = false,
    test: suspend NetworkTest.() -> Unit,
): TestResult = runTest { NetworkTest(this, testClock(), url, offlineSample).test() }

/** A network that a test replaces with another one. */
internal class FakeNetworkChanges : NetworkChanges {
    private val changes = MutableStateFlow(0)
    var isOnline = true

    fun change() = changes.update { it + 1 }

    override fun count(): Int = changes.value

    override suspend fun awaitOtherThan(seen: Int) {
        changes.first { it != seen }
    }

    override fun isThere(): Boolean = isOnline
}

/** A [TokenSource] whose token a test sets. As the interface asks, it gives out no token reported refused. */
internal class FakeTokenSource : TokenSource {
    var token: String? = null
    val refused = mutableListOf<String>()

    override suspend fun current(): String? = token.takeIf { it !in refused }

    override suspend fun reportRefused(token: String) {
        refused += token
    }

    override suspend fun refresh(): String? = null
}

/** Which requests reached the server, in order, by the label they were sent with. */
internal val ScriptedHttpEngine.labels: List<String> get() = requests.map { Label.find(it.body)!!.groupValues[1] }

/** When each request reached the server, counted from the start of the test. */
internal val ScriptedHttpEngine.sentAfter: List<Duration> get() = requests.map { it.sentAt - TestStart }

private val Label = Regex(""""label":"([^"]*)"""")
