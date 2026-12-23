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
    val throttle = AniListThrottle(clock, TestDispatcherProvider(dispatcher))
    val tokens = FakeTokenSource()
    private val client = createApolloClient(
        config = NetworkConfig(
            graphQlUrl = url,
            userAgent = "AniKanso",
            timeout = 30.seconds,
            maxRetries = 0,
            retryDelay = 1.seconds,
            logRequests = false,
            offlineSample = offlineSample,
        ),
        throttle = throttle,
        tokens = tokens,
        reports = reports,
        dispatcher = dispatcher,
        engine = engine,
    )

    /** Which requests reached the server, in order, by the label they were sent with. */
    val sentLabels: List<String>
        get() = engine.requests.map { Label.find(it.body)!!.groupValues[1] }

    /** When each request reached the server, counted from the start of the test. */
    val sentAfter: List<Duration> get() = engine.requests.map { it.sentAt - TestStart }

    /** Sends a query. The result is what a remote data source would get. */
    fun send(label: String, lane: Lane? = Lane.Now): Deferred<Result<Operation.Data>> =
        send(client.query(TestQuery(label)), lane)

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

private val Label = Regex(""""label":"([^"]*)"""")
