// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.CustomScalarAdapters
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.Query
import com.apollographql.apollo.api.variablesJson
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import dev.vlamikx.anikanso.core.common.Lane
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Gives identical queries that are in flight together one request, and so one answer (ADR-0073). They are identical when
 * the operation and its variables are. A mutation is never shared: sent twice, it is meant twice. Nor is a query with a
 * candidate token, whose answer is about that token.
 *
 * The shared request runs in [scope], not in a caller, so it goes on while at least one caller waits for it.
 */
internal class InFlightQueries(private val scope: CoroutineScope) : ApolloInterceptor {

    /** Guards [inFlight] and the count of each request's waiters. */
    private val mutex = Mutex()
    private val inFlight = mutableMapOf<QueryKey, SharedRequest>()

    override fun <D : Operation.Data> intercept(
        request: ApolloRequest<D>,
        chain: ApolloInterceptorChain,
    ): Flow<ApolloResponse<D>> {
        if (request.operation !is Query<*> || request.candidateToken != null) return chain.proceed(request)
        return flow {
            val key = request.key()
            val shared = join(key, request, chain)
            val responses = try {
                shared.responses.await()
            } finally {
                withContext(NonCancellable) { leave(key, shared) }
            }
            responses.forEach { response ->
                @Suppress("UNCHECKED_CAST") // The same operation id means the same operation, and so the same data.
                emit((response as ApolloResponse<D>).newBuilder().requestUuid(request.requestUuid).build())
            }
        }
    }

    private suspend fun join(key: QueryKey, request: ApolloRequest<*>, chain: ApolloInterceptorChain): SharedRequest =
        mutex.withLock {
            val lane = request.requestLane.lane.value
            // An answer that has arrived already is shared with nobody new: what it says may have changed since.
            val shared = inFlight[key]?.takeIf { it.responses.isActive }
                ?: send(request, lane, chain).also { inFlight[key] = it }
            if (lane == Lane.Now) shared.lane.promote()
            shared.waiters++
            shared
        }

    private fun send(request: ApolloRequest<*>, lane: Lane, chain: ApolloInterceptorChain): SharedRequest {
        // A lane of its own, so that promoting this request moves no other one.
        val sharedLane = RequestLane(lane)
        val sent = request.newBuilder().addExecutionContext(sharedLane).build()
        return SharedRequest(sharedLane, scope.async { chain.proceed(sent).toList() })
    }

    private suspend fun leave(key: QueryKey, shared: SharedRequest) = mutex.withLock {
        shared.waiters--
        if (shared.waiters == 0) {
            shared.responses.cancel()
            if (inFlight[key] === shared) inFlight -= key
        }
    }

    private data class QueryKey(val operationId: String, val variables: String)

    private fun ApolloRequest<*>.key() = QueryKey(
        operationId = operation.id(),
        variables = operation.variablesJson(executionContext[CustomScalarAdapters] ?: CustomScalarAdapters.Empty),
    )

    private class SharedRequest(val lane: RequestLane, val responses: Deferred<List<ApolloResponse<*>>>) {
        var waiters = 0
    }
}
