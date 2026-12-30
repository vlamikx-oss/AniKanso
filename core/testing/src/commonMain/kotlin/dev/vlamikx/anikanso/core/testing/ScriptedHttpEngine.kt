// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.testing

import com.apollographql.apollo.api.http.HttpHeader
import com.apollographql.apollo.api.http.HttpMethod
import com.apollographql.apollo.api.http.HttpRequest
import com.apollographql.apollo.api.http.HttpResponse
import com.apollographql.apollo.exception.ApolloNetworkException
import com.apollographql.apollo.network.http.HttpEngine
import kotlinx.coroutines.delay
import okio.Buffer
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Stands in for the server under a real `ApolloClient`: it answers each request with the next queued [ScriptedAnswer]
 * and records what was sent. A request with no answer left fails the test.
 *
 * ```
 * val clock = testClock()
 * val engine = ScriptedHttpEngine(clock)
 * engine.enqueue(ScriptedAnswer(rateLimit = 30, rateLimitRemaining = 29))
 * ```
 */
class ScriptedHttpEngine(private val clock: Clock) : HttpEngine {

    private val answers = ArrayDeque<ScriptedAnswer>()
    private val recorded = mutableListOf<SentRequest>()

    /** Every request sent so far, the oldest first. */
    val requests: List<SentRequest> get() = recorded.toList()

    /** Queues [answer] for the next [times] requests that have none yet. */
    fun enqueue(answer: ScriptedAnswer, times: Int = 1) = repeat(times) { answers += answer }

    override suspend fun execute(request: HttpRequest): HttpResponse {
        recorded += SentRequest(
            method = request.method,
            url = request.url,
            headers = request.headers,
            contentType = request.body?.contentType,
            body = request.body?.let { body -> Buffer().also(body::writeTo).readUtf8() }.orEmpty(),
            sentAt = clock.now(),
        )
        val answer = checkNotNull(answers.removeFirstOrNull()) { "No answer is queued for request ${recorded.size}." }
        delay(answer.after)
        answer.failure?.let { throw ApolloNetworkException("The scripted network failure", it) }
        return HttpResponse.Builder(answer.status)
            .headers(answer.httpHeaders())
            .body(Buffer().writeUtf8(answer.body))
            .build()
    }
}

/** A request that reached [ScriptedHttpEngine]. */
class SentRequest(
    val method: HttpMethod,
    val url: String,
    private val headers: List<HttpHeader>,
    /** What an engine sends as `Content-Type`. */
    val contentType: String?,
    /** The JSON that was posted. */
    val body: String,
    /** The test clock's time. */
    val sentAt: Instant,
) {
    /** The value of the header [name], in any case, or null when the request doesn't have it. */
    fun header(name: String): String? = headers.firstOrNull { it.name.equals(name, ignoreCase = true) }?.value
}

/** One answer of [ScriptedHttpEngine]. A header left null isn't sent. */
data class ScriptedAnswer(
    val status: Int = 200,
    val body: String = """{"data":{}}""",
    /** `Retry-After`, in whole seconds. */
    val retryAfter: Duration? = null,
    /** `X-RateLimit-Limit`: how many requests a minute the server allows. */
    val rateLimit: Int? = null,
    /** `X-RateLimit-Remaining`: how many are left. */
    val rateLimitRemaining: Int? = null,
    /** `X-RateLimit-Reset`: when the lockout ends, sent as Unix seconds. */
    val rateLimitReset: Instant? = null,
    /** The number that `X-RateLimit-Reset` has instead, when it isn't in seconds. */
    val rawRateLimitReset: Long? = null,
    /** `Date`, as HTTP writes it: `Thu, 15 Jan 2026 18:00:00 GMT`. */
    val date: String? = null,
    /** How long the server takes to answer. */
    val after: Duration = Duration.ZERO,
    /** Thrown instead of answering, as the real engine does when the network is down. */
    val failure: Exception? = null,
) {
    internal fun httpHeaders(): List<HttpHeader> = listOfNotNull(
        retryAfter?.let { HttpHeader("Retry-After", it.inWholeSeconds.toString()) },
        rateLimit?.let { HttpHeader("X-RateLimit-Limit", it.toString()) },
        rateLimitRemaining?.let { HttpHeader("X-RateLimit-Remaining", it.toString()) },
        (rawRateLimitReset ?: rateLimitReset?.epochSeconds)?.let { HttpHeader("X-RateLimit-Reset", it.toString()) },
        date?.let { HttpHeader("Date", it) },
    )

    companion object {
        /** What AniList answers when the request's token was revoked or is malformed (ADR-0073). */
        val InvalidToken = ScriptedAnswer(
            status = 400,
            body = """{"errors":[{"message":"Invalid token","status":400}],"data":null}""",
        )
    }
}
