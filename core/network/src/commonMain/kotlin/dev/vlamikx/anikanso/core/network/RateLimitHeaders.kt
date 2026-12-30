// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.http.HttpHeader
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.network.http.HttpInfo
import kotlinx.datetime.format.DateTimeComponents
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

// What an answer says of its server's rate limit. AniList and AnimeThemes.moe use the same headers.

/** The answer's HTTP status. Null when no answer came. */
internal val ApolloResponse<*>.httpStatus: Int?
    get() = executionContext[HttpInfo]?.statusCode ?: (exception as? ApolloHttpException)?.statusCode

/** The answer's HTTP headers, of an error status too. Null when no answer came. */
internal val ApolloResponse<*>.httpHeaders: List<HttpHeader>?
    get() = executionContext[HttpInfo]?.headers ?: (exception as? ApolloHttpException)?.headers

/** How many requests a minute the server allows. */
internal val List<HttpHeader>.rateLimit: Int? get() = valueOf("X-RateLimit-Limit")?.toIntOrNull()

/** How many of them are left. */
internal val List<HttpHeader>.rateLimitRemaining: Int? get() = valueOf("X-RateLimit-Remaining")?.toIntOrNull()

/** When the server takes requests again after a 429, as the number it sent. */
internal val List<HttpHeader>.rateLimitReset: Long? get() = valueOf("X-RateLimit-Reset")?.toLongOrNull()

/** The wait the server asks for, or null when it names none. */
internal val List<HttpHeader>.retryAfter: Duration?
    get() = valueOf("Retry-After")?.toLongOrNull()?.seconds?.takeIf { it.isPositive() }

/** When the server answered, by its own clock. */
internal val List<HttpHeader>.serverTime: Instant?
    get() = valueOf("Date")?.let(DateTimeComponents.Formats.RFC_1123::parseOrNull)?.toInstantUsingOffset()

/** The value of the header [name], in any case. HTTP/2 sends every name in lower case. */
private fun List<HttpHeader>.valueOf(name: String): String? =
    firstOrNull { it.name.equals(name, ignoreCase = true) }?.value

internal const val TOO_MANY_REQUESTS = 429
