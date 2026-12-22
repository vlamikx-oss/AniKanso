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
import dev.vlamikx.anikanso.core.common.AniListLockout
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.Lane
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.format.DateTimeComponents
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * The one gate every AniList request passes, which keeps the app inside AniList's rate limit (ADR-0073). A request
 * that would go over it waits here for its turn, so its caller sees a slow answer instead of an error. So does one that
 * AniList answers with a 429: it is sent again once the wait AniList asks for is over.
 *
 * [Lane.Now] always goes first. [Lane.Later] goes only while more than a third of the limit is left. Within a lane,
 * the first request in is the first one out. While AniList isn't answering, Later pauses, and Now goes on: whoever
 * waits is told at once.
 *
 * Every operation costs one, because each has a single top-level field (`[AF-NET-01]`).
 */
@SingleIn(AppScope::class)
@Inject
class AniListThrottle(private val clock: Clock, dispatchers: DispatcherProvider) :
    ApolloInterceptor,
    ServerClock,
    AniListLockout {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /** Guards every other property but the flows. */
    private val mutex = Mutex()
    private val budget = RateBudget()
    private val waiting = mutableSetOf<Turn>()
    private var nextTicket = 0L

    /** Stops both lanes after a 429. */
    private val hold = Pause()
    private var holdTimer: Job? = null

    /** Stops [Lane.Later] while AniList isn't answering. */
    private val outage = Pause()
    private var nextOutagePause = FirstOutagePause

    /** Counts what may let a waiting request go: an answer, a request sent, a waiter gone. */
    private val changes = MutableStateFlow(0)

    private val serverOffset = MutableStateFlow<Duration?>(null)
    override val offset: Duration? get() = serverOffset.value

    private val lockedOutUntil = MutableStateFlow<Instant?>(null)
    override val until: StateFlow<Instant?> = lockedOutUntil.asStateFlow()

    override fun <D : Operation.Data> intercept(
        request: ApolloRequest<D>,
        chain: ApolloInterceptorChain,
    ): Flow<ApolloResponse<D>> = flow {
        val turn = Turn(request.requestLane.lane)
        do {
            awaitTurn(turn)
            var isLockedOut = false
            emitAll(
                chain.proceed(request).transformWhile { response ->
                    learnFrom(response)
                    isLockedOut = response.httpStatus == TOO_MANY_REQUESTS
                    if (!isLockedOut) emit(response)
                    !isLockedOut
                },
            )
            turn.isResend = true
        } while (isLockedOut)
    }

    /** Returns once the request may go, with its cost spent. A cancellation while it waits spends nothing. */
    private suspend fun awaitTurn(turn: Turn) {
        mutex.withLock {
            if (!turn.isResend) turn.ticket = nextTicket++
            waiting += turn
        }
        try {
            while (true) {
                val seen = changes.value
                val wait = mutex.withLock {
                    val now = clock.now()
                    updateLockout(now)
                    turn.followItsRequest()
                    if (turn === firstWaiting(turn.lane)) {
                        if (mayGo(turn.lane, now)) {
                            budget.spend(now)
                            return
                        }
                        untilItMayGo(turn.lane, now)
                    } else {
                        null
                    }
                }
                val somethingChanged = combine(changes, turn.requestedLane) { change, lane ->
                    change != seen || lane != turn.lane
                }
                if (wait == null) {
                    somethingChanged.first { it }
                } else {
                    withTimeoutOrNull(wait) { somethingChanged.first { it } }
                }
            }
        } finally {
            withContext(NonCancellable) { mutex.withLock { waiting -= turn } }
            changes.update { it + 1 }
        }
    }

    /** Moves a request that was promoted meanwhile to its new lane, behind those already there. */
    private fun Turn.followItsRequest() {
        val requested = requestedLane.value
        if (lane == requested) return
        lane = requested
        ticket = nextTicket++
    }

    private fun firstWaiting(lane: Lane): Turn? = waiting.filter { it.lane == lane }.minWithOrNull(TurnOrder)

    /** Whether the first request of [lane] may go at [now]. */
    private fun mayGo(lane: Lane, now: Instant): Boolean = hold.left(now) == Duration.ZERO &&
        when (lane) {
            Lane.Now -> budget.left(now) > 0

            Lane.Later ->
                firstWaiting(Lane.Now) == null && outage.left(now) == Duration.ZERO && budget.isAboveReserve(now)
        }

    /** How long the first request of [lane] waits at [now] unless something changes, or null when only a change helps. */
    private fun untilItMayGo(lane: Lane, now: Instant): Duration? {
        val pause = if (lane == Lane.Later) maxOf(hold.left(now), outage.left(now)) else hold.left(now)
        return pause.takeIf { it > Duration.ZERO } ?: budget.untilItGrows(now)
    }

    private suspend fun learnFrom(response: ApolloResponse<*>) {
        val headers = response.httpHeaders ?: return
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
            when {
                response.httpStatus == TOO_MANY_REQUESTS -> holdBothLanes(headers, now)
                response.exception?.toAppError() is AppError.NotAnswering -> pauseLater(headers, now)
                response.exception == null -> endOutage()
            }
        }
        changes.update { it + 1 }
    }

    private fun holdBothLanes(headers: List<HttpHeader>, now: Instant) {
        budget.forgetRemaining()
        hold.atLeast(headers.retryAfter ?: headers.untilReset(now) ?: DefaultHold, now)
        updateLockout(now)
        // Nobody may be waiting when the hold ends, so a timer ends the lockout.
        holdTimer?.cancel()
        holdTimer = scope.launch {
            while (true) {
                val left = mutex.withLock {
                    val time = clock.now()
                    updateLockout(time)
                    hold.left(time)
                }
                if (left == Duration.ZERO) return@launch
                delay(left)
            }
        }
    }

    private fun updateLockout(now: Instant) {
        val left = hold.left(now)
        lockedOutUntil.value = if (left > Duration.ZERO) now + left else null
    }

    private fun pauseLater(headers: List<HttpHeader>, now: Instant) {
        val retryAfter = headers.retryAfter
        when {
            // AniList knows best, even when it names a shorter wait than the one that runs.
            retryAfter != null -> outage.restart(retryAfter, now)

            // Requests that were in flight together fail together. Only the first failure counts, or a single outage
            // would reach the longest pause at once.
            outage.left(now) == Duration.ZERO -> {
                outage.restart(nextOutagePause, now)
                nextOutagePause = minOf(nextOutagePause * 2, LongestOutagePause)
            }
        }
    }

    private fun endOutage() {
        outage.end()
        nextOutagePause = FirstOutagePause
    }

    /** When AniList's `X-RateLimit-Reset` comes, which is Unix seconds by AniList's clock. Null when it has passed. */
    private fun List<HttpHeader>.untilReset(now: Instant): Duration? = valueOf("X-RateLimit-Reset")?.toLongOrNull()
        ?.let { Instant.fromEpochSeconds(it) - (now + (offset ?: Duration.ZERO)) }
        ?.takeIf { it.isPositive() }

    /** A request's place among the waiting ones. */
    private class Turn(val requestedLane: StateFlow<Lane>) {
        /** The lane it waits in, which follows [requestedLane]. */
        var lane = requestedLane.value
        var ticket = 0L

        /** Whether AniList has answered it with a 429 already. Then it goes before the others in its lane. */
        var isResend = false
    }

    private companion object {
        const val TOO_MANY_REQUESTS = 429

        /** How long AniList locks a client out, when its answer doesn't tell. */
        val DefaultHold = 1.minutes

        val FirstOutagePause = 2.minutes
        val LongestOutagePause = 30.minutes

        val TurnOrder = compareBy<Turn>({ !it.isResend }, { it.ticket })
    }
}

/** The answer's HTTP status. Null when no answer came. */
private val ApolloResponse<*>.httpStatus: Int?
    get() = executionContext[HttpInfo]?.statusCode ?: (exception as? ApolloHttpException)?.statusCode

/** The answer's HTTP headers, of an error status too. Null when no answer came. */
private val ApolloResponse<*>.httpHeaders: List<HttpHeader>?
    get() = executionContext[HttpInfo]?.headers ?: (exception as? ApolloHttpException)?.headers

/** The wait AniList asks for, or null when it names none. */
private val List<HttpHeader>.retryAfter: Duration?
    get() = valueOf("Retry-After")?.toLongOrNull()?.seconds?.takeIf { it.isPositive() }

/** The value of the header [name], in any case. HTTP/2 sends every name in lower case. */
private fun List<HttpHeader>.valueOf(name: String): String? =
    firstOrNull { it.name.equals(name, ignoreCase = true) }?.value
