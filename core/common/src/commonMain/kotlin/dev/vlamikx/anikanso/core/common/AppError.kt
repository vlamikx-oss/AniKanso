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

    /** The server answered with the HTTP error status [code]. */
    class Http(val code: Int, cause: Throwable? = null) : AppError(cause)

    /** The GraphQL server answered with [errors] instead of data. */
    class GraphQl(val errors: List<String>, cause: Throwable? = null) : AppError(cause)

    /** What was asked for doesn't exist. */
    class NotFound(cause: Throwable? = null) : AppError(cause)

    /** A failure that fits none of the other kinds. */
    class Unknown(cause: Throwable? = null) : AppError(cause)
}
