// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.exception.ApolloNetworkException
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

    is ApolloHttpException -> AppError.Http(code = statusCode, cause = this)

    // Any other I/O failure, should one arrive without Apollo's wrapper.
    is IOException -> AppError.Network(this)

    else -> AppError.Unknown(this)
}
