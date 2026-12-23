// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.Error
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.exception.ApolloNetworkException
import com.apollographql.apollo.exception.DefaultApolloException
import dev.vlamikx.anikanso.core.common.AppError
import kotlinx.io.IOException

/**
 * What a failed Apollo request means, as an [AppError]. A `data` Layer maps every failure with it, so no network
 * library's exception reaches the Presentation layer. [executeForData] already does it.
 */
fun Throwable.toAppError(): AppError = when (this) {
    is AppError -> this

    // Apollo reports every I/O failure this way: no connection, a timeout, a response that was cut off.
    is ApolloNetworkException -> AppError.Network(this)

    // `FailureInterceptor` has read the body and left its verdict as the cause.
    is ApolloHttpException -> cause as? AppError ?: toAppError(errors = emptyList())

    // An interceptor of ours refused to send the request, for this cause.
    is DefaultApolloException -> cause as? AppError ?: AppError.Unknown(this)

    // Any other I/O failure, should one arrive without Apollo's wrapper.
    is IOException -> AppError.Network(this)

    else -> AppError.Unknown(this)
}

/** What an HTTP error status means, given the GraphQL [errors] in its body (ADR-0073). */
internal fun ApolloHttpException.toAppError(errors: List<Error>): AppError = when (statusCode) {
    BAD_REQUEST -> when {
        errors.any { it.message == INVALID_TOKEN } -> AppError.TokenRefused(this)

        errors.any { INVALID_ID in it.validation["id"].orEmpty() } -> AppError.Validation.InvalidId(this)

        errors.any { it.validation.isNotEmpty() } ->
            AppError.Validation.Other(errors.flatMap { it.validation.values.flatten() }, this)

        else -> AppError.Http(statusCode, this)
    }

    UNAUTHORIZED -> AppError.Unauthorized(this)

    FORBIDDEN -> when {
        errors.any { it.saysApiIsDisabled } -> AppError.NotAnswering(this)
        else -> AppError.Http(statusCode, this)
    }

    NOT_FOUND -> AppError.NotFound(this)

    in NotAnsweringStatuses -> AppError.NotAnswering(this)

    else -> AppError.Http(statusCode, this)
}

/** What AniList finds wrong with each argument: `"validation": {"score": ["The score must be a number."]}`. */
private val Error.validation: Map<String, List<String>>
    get() = (nonStandardFields?.get("validation") as? Map<*, *>).orEmpty().entries.associate { (argument, messages) ->
        argument.toString() to (messages as? List<*> ?: listOf(messages)).map { it.toString() }
    }

/** AniList's whole message is "The AniList API has been temporarily disabled due to severe stability issues. …". */
private val Error.saysApiIsDisabled: Boolean
    get() = message.contains("API") && message.contains("disabled", ignoreCase = true)

private const val INVALID_TOKEN = "Invalid token"
private const val INVALID_ID = "The selected id is invalid."

private const val BAD_REQUEST = 400
private const val UNAUTHORIZED = 401
private const val FORBIDDEN = 403
private const val NOT_FOUND = 404

/** Bad gateway, unavailable, gateway timeout, and Cloudflare's "a timeout occurred" when AniList is overloaded. */
private val NotAnsweringStatuses = setOf(502, 503, 504, 524)
