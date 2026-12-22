// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.http.HttpHeader
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import com.apollographql.apollo.network.http.HttpInfo
import dev.vlamikx.anikanso.core.common.Lane
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.format.DateTimeComponents
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * The one gate every AniList request passes, which keeps the app inside AniList's rate limit (ADR-0073). A request
 * that would go over it waits here for its turn, so its caller sees a slow answer instead of an error.
 *
 * [Lane.Now] always goes first. [Lane.Later] goes only while more than a third of the limit is left. Within a lane,
 * the first request in is the first one out.
 *
 * Every operation costs one, because each has a single top-level field (`[AF-NET-01]`).
 */
@SingleIn(AppScope::class)
@Inject
class AniListThrottle(private val clock: Clock) :
    ApolloInterceptor,
    ServerClock {

    /** Guards [budget] and [queues]. */
    private val mutex = Mutex()
    private val budget = RateBudget()
    private val queues = Lane.entries.associateWith { ArrayDeque<Turn>() }

    /** Counts what may let a waiting request go: an answer, a request sent, a waiter gone. */
    private val changes = MutableStateFlow(0)

    private val serverOffset = MutableStateFlow<Duration?>(null)
    override val offset: Duration? get() = serverOffset.value

    override fun <D : Operation.Data> intercept(
        request: ApolloRequest<D>,
        chain: ApolloInterceptorChain,
    ): Flow<ApolloResponse<D>> = flow {
        awaitTurn(request.executionContext[RequestLane]?.lane ?: Lane.Now)
        emitAll(chain.proceed(request).onEach { response -> response.httpHeaders?.let { learnFrom(it) } })
    }

    /** Returns once the request may go, with its cost spent. A cancellation while it waits spends nothing. */
    private suspend fun awaitTurn(lane: Lane) {
        val queue = queues.getValue(lane)
        val turn = Turn()
        mutex.withLock { queue += turn }
        try {
            while (true) {
                val seen = changes.value
                val wait = mutex.withLock {
                    val now = clock.now()
                    if (queue.first() === turn) {
                        if (mayGo(lane, now)) {
                            budget.spend(now)
                            return
                        }
                        budget.untilItGrows(now)
                    } else {
                        null
                    }
                }
                if (wait == null) {
                    changes.first { it != seen }
                } else {
                    withTimeoutOrNull(wait) { changes.first { it != seen } }
                }
            }
        } finally {
            withContext(NonCancellable) { mutex.withLock { queue -= turn } }
            changes.update { it + 1 }
        }
    }

    /** Whether the first request of [lane] may go at [now]. */
    private fun mayGo(lane: Lane, now: Instant): Boolean = when (lane) {
        Lane.Now -> budget.left(now) > 0
        Lane.Later -> queues.getValue(Lane.Now).isEmpty() && budget.isAboveReserve(now)
    }

    private suspend fun learnFrom(headers: List<HttpHeader>) {
        val now = clock.now()
        headers.valueOf("Date")?.let(DateTimeComponents.Formats.RFC_1123::parseOrNull)?.let { date ->
            serverOffset.value = date.toInstantUsingOffset() - now
        }
        mutex.withLock {
            budget.update(
                limit = headers.valueOf("X-RateLimit-Limit")?.toIntOrNull(),
                remaining = headers.valueOf("X-RateLimit-Remaining")?.toIntOrNull(),
                now = now,
            )
        }
        changes.update { it + 1 }
    }

    /** A waiting request's place in its lane. */
    private class Turn
}

/** The answer's HTTP headers, of an error status too. Null when no answer came. */
private val ApolloResponse<*>.httpHeaders: List<HttpHeader>?
    get() = executionContext[HttpInfo]?.headers ?: (exception as? ApolloHttpException)?.headers

/** The value of the header [name], in any case. HTTP/2 sends every name in lower case. */
private fun List<HttpHeader>.valueOf(name: String): String? =
    firstOrNull { it.name.equals(name, ignoreCase = true) }?.value
