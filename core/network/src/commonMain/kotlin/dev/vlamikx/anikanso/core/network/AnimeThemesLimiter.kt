// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.http.HttpHeader
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Keeps the app inside AnimeThemes.moe's rate limit (ADR-0079). It counts as [AniListThrottle] does, with a budget of
 * its own and without lanes: the first request in is the first one out. One that is answered with a 429 waits as long
 * as the answer asks and is sent again, so its caller sees a slow answer instead of an error. Any other failure is the
 * caller's.
 */
@SingleIn(AppScope::class)
@Inject
class AnimeThemesLimiter(private val clock: Clock) : ApolloInterceptor {

    /** Held by the request whose turn is next, while it waits. The others queue for it in the order they came. */
    private val line = Mutex()

    /** Guards [budget] and [hold]. */
    private val mutex = Mutex()
    private val budget = RateBudget(INITIAL_LIMIT)

    /** Stops every request after a 429. */
    private val hold = Pause()

    /** Counts the answers. Each may let a waiting request go. */
    private val answers = MutableStateFlow(0)

    override fun <D : Operation.Data> intercept(
        request: ApolloRequest<D>,
        chain: ApolloInterceptorChain,
    ): Flow<ApolloResponse<D>> = flow {
        do {
            awaitTurn()
            var isLockedOut = false
            emitAll(
                chain.proceed(request).transformWhile { response ->
                    learnFrom(response)
                    isLockedOut = response.httpStatus == TOO_MANY_REQUESTS
                    if (!isLockedOut) emit(response)
                    !isLockedOut
                },
            )
        } while (isLockedOut)
    }

    /** Returns once a request may go, with its cost spent. A cancellation while it waits spends nothing. */
    private suspend fun awaitTurn() = line.withLock {
        while (true) {
            val seen = answers.value
            val wait = mutex.withLock {
                val now = clock.now()
                val held = hold.left(now)
                when {
                    held > Duration.ZERO -> held

                    budget.left(now) > 0 -> {
                        budget.spend(now)
                        return@withLock null
                    }

                    else -> budget.untilItGrows(now) ?: Duration.ZERO
                }
            } ?: break
            withTimeoutOrNull(wait) { answers.first { it != seen } }
        }
    }

    private suspend fun learnFrom(response: ApolloResponse<*>) {
        val headers = response.httpHeaders ?: return
        val now = clock.now()
        mutex.withLock {
            budget.update(headers.rateLimit, headers.rateLimitRemaining, now)
            if (response.httpStatus == TOO_MANY_REQUESTS) {
                budget.forgetRemaining()
                hold.atLeast(headers.retryAfter ?: headers.untilReset(now) ?: DefaultHold, now)
            }
        }
        answers.update { it + 1 }
    }

    /** Until `X-RateLimit-Reset`, by the server's clock if the answer has its time. Null when that has passed. */
    private fun List<HttpHeader>.untilReset(now: Instant): Duration? = rateLimitReset
        ?.let { if (it > LATEST_SECONDS) Instant.fromEpochMilliseconds(it) else Instant.fromEpochSeconds(it) }
        ?.let { it - (serverTime ?: now) }
        ?.takeIf { it.isPositive() }

    private companion object {
        /** AnimeThemes' limit today, until its first answer tells. */
        const val INITIAL_LIMIT = 90

        /** The year 2200 in Unix seconds. A larger number is in milliseconds. */
        const val LATEST_SECONDS = 7_258_118_400

        /** How long to wait after a 429 that doesn't tell. */
        val DefaultHold = 1.minutes
    }
}
