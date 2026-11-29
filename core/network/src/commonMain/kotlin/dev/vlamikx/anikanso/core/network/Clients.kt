// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import co.touchlab.kermit.Logger
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.network.http.DefaultHttpEngine
import com.apollographql.apollo.network.http.LoggingInterceptor
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.HttpMethod
import io.ktor.serialization.kotlinx.json.json
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import io.ktor.client.plugins.logging.Logger as KtorLogger

// Neither function names an engine. Ktor finds OkHttp on the classpath and Apollo uses its default engine, which is
// OkHttp too, so there is no platform-specific network code (ADR-0031).

/** The Ktor client, set up from [config]. */
internal fun createHttpClient(config: NetworkConfig): HttpClient = HttpClient { configureFrom(config) }

/**
 * Sets a Ktor client up from [config]. A `data` Layer's test applies it to a client on a mock engine, so the REST call
 * under test meets the app's real setup.
 */
fun HttpClientConfig<*>.configureFrom(config: NetworkConfig) {
    // An error status throws a `ResponseException`, which `toAppError` maps to `AppError.Http`. Without this it would
    // look like an answer. Coil treats either as a failed image.
    expectSuccess = true
    // A relative path goes to the REST API. Coil's picture URLs are absolute, so they are left alone.
    defaultRequest {
        url(config.restUrl)
    }
    install(UserAgent) {
        agent = config.userAgent
    }
    install(HttpTimeout) {
        connectTimeoutMillis = config.timeout.inWholeMilliseconds
        socketTimeoutMillis = config.timeout.inWholeMilliseconds
    }
    install(HttpRequestRetry) {
        // Sending a request twice must not do a thing twice, so only an idempotent request is retried.
        retryIf(config.maxRetries) { request, response ->
            request.method in idempotentMethods && response.status.value in SERVER_ERRORS
        }
        // A timeout isn't retried: the user has already waited the whole timeout once. Nor is a request that never
        // reached the server: without a connection the repository answers from its cache at once instead.
        retryOnExceptionIf(config.maxRetries) { request, cause ->
            request.method in idempotentMethods && cause is IOException && !cause.isTimeout() &&
                !cause.meansNoConnection()
        }
        delayMillis { retry -> config.retryDelay.inWholeMilliseconds shl (retry - 1).coerceAtLeast(0) }
    }
    install(ContentNegotiation) {
        // The API may add fields. A response with one more than a DTO declares must still be read.
        json(Json { ignoreUnknownKeys = true })
    }
    if (config.logRequests) {
        install(Logging) {
            // The request line and the response status, without headers or bodies.
            level = LogLevel.INFO
            logger = object : KtorLogger {
                override fun log(message: String) = networkLog.d(message)
            }
        }
    }
}

/** The Apollo client, set up from the same [config]. */
internal fun createApolloClient(config: NetworkConfig): ApolloClient {
    val builder = ApolloClient.Builder()
        .serverUrl(config.graphQlUrl)
        .httpEngine(DefaultHttpEngine(timeoutMillis = config.timeout.inWholeMilliseconds))
        .addHttpHeader("User-Agent", config.userAgent)
    if (config.logRequests) {
        builder.addHttpInterceptor(
            // `BASIC` is the request line and the response status. Apollo puts an empty line between the two, which
            // isn't worth a log entry.
            LoggingInterceptor(LoggingInterceptor.Level.BASIC) { message ->
                if (message.isNotBlank()) networkLog.d(message)
            },
        )
    }
    return builder.build()
}

internal val networkLog = Logger.withTag("Network")

/** The methods that change nothing more when a request is sent twice (RFC 9110, §9.2.2). */
private val idempotentMethods = setOf(
    HttpMethod.Get,
    HttpMethod.Head,
    HttpMethod.Options,
    HttpMethod.Put,
    HttpMethod.Delete,
)

private val SERVER_ERRORS = 500..599

private fun Throwable.isTimeout() =
    this is HttpRequestTimeoutException || this is ConnectTimeoutException || this is SocketTimeoutException
