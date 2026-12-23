// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

/**
 * Why an operation failed. A repository returns a `Result` whose failure is always one of these, so the Presentation
 * layer never sees an exception type that belongs to a network or database library.
 */
sealed class AppError(cause: Throwable?) : Exception(cause) {

    /** The request got no usable answer: no connection, a timeout, or a response that was cut off. */
    class Network(cause: Throwable? = null) : AppError(cause)

    /** AniList is down, overloaded or switched off. Every other request would fail as well (ADR-0073). */
    class NotAnswering(cause: Throwable? = null) : AppError(cause)

    /** AniList no longer accepts the token the request was sent with. The token is never sent again (ADR-0073). */
    class TokenRefused(cause: Throwable? = null) : AppError(cause)

    /** A request only the Viewer may make was sent without a token. That is a bug in the app: the Session goes on. */
    class Unauthorized(cause: Throwable? = null) : AppError(cause)

    /** AniList rejected what the request asked it to do. Sending the same request again can't help. */
    sealed class Validation(cause: Throwable?) : AppError(cause) {

        /** The id in the request is gone from AniList: a Library entry deleted elsewhere, say (ADR-0066). */
        class InvalidId(cause: Throwable? = null) : Validation(cause)

        /** Anything else AniList finds wrong with the request, in its own [messages]. */
        class Other(val messages: List<String>, cause: Throwable? = null) : Validation(cause)
    }

    /** The server answered with the HTTP error status [code]. */
    class Http(val code: Int, cause: Throwable? = null) : AppError(cause)

    /** The GraphQL server answered with [errors] instead of data. */
    class GraphQl(val errors: List<String>, cause: Throwable? = null) : AppError(cause)

    /** What was asked for doesn't exist. */
    class NotFound(cause: Throwable? = null) : AppError(cause)

    /** A failure that fits none of the other kinds. */
    class Unknown(cause: Throwable? = null) : AppError(cause)

    /** The desktop's keyring stayed locked, so it can't keep a new token (ADR-0069). */
    class KeyringLocked : AppError(cause = null)
}
