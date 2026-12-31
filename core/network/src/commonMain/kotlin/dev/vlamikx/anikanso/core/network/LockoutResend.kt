// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile

/**
 * Sends [request] once [awaitTurn] returns, and again after each 429, so its caller sees a slow answer instead of an
 * error. [awaitTurn] is told whether the request was sent before. [learnFrom] gets every answer, a 429 too.
 */
internal fun <D : Operation.Data> ApolloInterceptorChain.proceedUntilLetIn(
    request: ApolloRequest<D>,
    awaitTurn: suspend (isResend: Boolean) -> Unit,
    learnFrom: suspend (ApolloResponse<D>) -> Unit,
): Flow<ApolloResponse<D>> = flow {
    var isResend = false
    do {
        awaitTurn(isResend)
        var isLockedOut = false
        emitAll(
            proceed(request).transformWhile { response ->
                learnFrom(response)
                isLockedOut = response.httpStatus == TOO_MANY_REQUESTS
                if (!isLockedOut) emit(response)
                !isLockedOut
            },
        )
        isResend = true
    } while (isLockedOut)
}
