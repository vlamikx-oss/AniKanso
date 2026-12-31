// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import co.touchlab.kermit.Logger
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.network.http.DefaultHttpEngine
import com.apollographql.apollo.network.http.HttpEngine
import com.apollographql.apollo.network.http.LoggingInterceptor
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.HttpMethod
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.io.IOException
import io.ktor.client.plugins.logging.Logger as KtorLogger

// Neither function names an engine. Ktor finds OkHttp on the classpath and Apollo uses its default engine, which is
// OkHttp too, so there is no platform-specific network code (ADR-0031).

/** The Ktor client, set up from [config]. */
internal fun createHttpClient(config: NetworkConfig): HttpClient = HttpClient { configureFrom(config) }

/**
 * Sets a Ktor client up from [config], for the pictures Coil loads through it (ADR-0026). `HttpRetryTest` applies it to
 * a client on a mock engine.
 */
internal fun HttpClientConfig<*>.configureFrom(config: NetworkConfig) {
    // An error status throws. Coil treats that as a failed picture.
    expectSuccess = true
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
        // reached the server: without a connection, trying again a second later rarely helps.
        retryOnExceptionIf(config.maxRetries) { request, cause ->
            request.method in idempotentMethods && cause is IOException && !cause.isTimeout() &&
                !cause.meansNoConnection()
        }
        delayMillis { retry -> config.retryDelay.inWholeMilliseconds shl (retry - 1).coerceAtLeast(0) }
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

/**
 * The AniList client, set up from the same [config]. Every request passes [throttle], and the ones to AniList carry the
 * token of [tokens]. How each one went is told to [reports]. The client runs on [dispatcher], and a test gives it and the
 * throttle virtual time and scripts the server with [engine].
 */
internal fun createApolloClient(
    config: NetworkConfig,
    throttle: AniListThrottle,
    tokens: TokenSource,
    reports: ConnectionReports,
    dispatcher: CoroutineDispatcher,
    engine: HttpEngine = DefaultHttpEngine(timeoutMillis = config.timeout.inWholeMilliseconds),
): ApolloClient = apolloClientBuilder(config.graphQlUrl, server = "AniList", config, dispatcher, engine)
    // `FailureInterceptor` reads and closes the bodies.
    .httpExposeErrorBody(true)
    // The order matters (ADR-0073): a duplicate never waits for the throttle, and a request that waited there gets
    // the token of the moment it is sent.
    .addInterceptor(InFlightQueries(CoroutineScope(SupervisorJob() + dispatcher)))
    .addInterceptor(throttle)
    .addInterceptor(TokenInterceptor(tokens))
    .addInterceptor(ConnectionReporter(reports))
    .addInterceptor(FailureInterceptor)
    .build()

/**
 * The AnimeThemes.moe client, set up from the same [config] (ADR-0079). Every request passes [limiter], and how it went is
 * told to [reports]. AniList's throttle and the token have no part in it. A test gives it virtual time and scripts the
 * server as for the other one.
 */
internal fun createAnimeThemesClient(
    config: NetworkConfig,
    limiter: AnimeThemesLimiter,
    reports: ConnectionReports,
    dispatcher: CoroutineDispatcher,
    engine: HttpEngine = DefaultHttpEngine(timeoutMillis = config.timeout.inWholeMilliseconds),
): ApolloClient = apolloClientBuilder(config.animeThemesUrl, server = "AnimeThemes", config, dispatcher, engine)
    .addInterceptor(limiter)
    .addInterceptor(ConnectionReporter(reports))
    .build()

/** What both clients have in common. [server] is the name of what answers at [url]. */
private fun apolloClientBuilder(
    url: String,
    server: String,
    config: NetworkConfig,
    dispatcher: CoroutineDispatcher,
    engine: HttpEngine,
): ApolloClient.Builder {
    val builder = ApolloClient.Builder()
        // Not `serverUrl`, which leaves the request's own URL empty: the token interceptor has to know where it goes.
        .url(url)
        .httpEngine(engine)
        .dispatcher(dispatcher)
        // First, so that a refused request never waits for its turn.
        .apply { if (config.offlineSample) addInterceptor(SampleRefusal(server)) }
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
    return builder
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
