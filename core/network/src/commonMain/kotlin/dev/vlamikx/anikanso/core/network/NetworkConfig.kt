// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import kotlin.time.Duration

/**
 * The settings the Ktor client and the Apollo client share, so that both talk to the network the same way
 * (ADR-0031).
 */
data class NetworkConfig(
    /** The GraphQL endpoint. Its schema is `src/commonMain/graphql/schema.graphqls` in this module. */
    val graphQlUrl: String,
    /**
     * The base of every REST request, ending in `/`. A `data` Layer asks for a path relative to it, such as
     * `client.get("episode/1")`.
     */
    val restUrl: String,
    /** Sent as the `User-Agent` header of every request. */
    val userAgent: String,
    /** How long connecting may take, and how long a connection may stay silent, before the request fails. */
    val timeout: Duration,
    /**
     * How many more times the Ktor client sends a request that got no answer or a server error. Only a request that
     * is safe to send twice, such as a `GET`, is sent again.
     */
    val maxRetries: Int,
    /** How long the Ktor client waits before the first retry. Each further retry waits twice as long as the last. */
    val retryDelay: Duration,
    /** Whether to log each request line and response status. Headers and bodies are never logged. */
    val logRequests: Boolean,
)
