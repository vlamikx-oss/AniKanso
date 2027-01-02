// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Sends [request] once [awaitTurn] returns, and again after each 429, so its caller sees a slow answer instead of an
 * error. So it does with a query that a change of the [network] cut off. [awaitTurn] is told whether the request was sent
 * before. [learnFrom] gets every answer, a 429 too.
 */
internal fun <D : Operation.Data> ApolloInterceptorChain.proceedUntilLetIn(
    request: ApolloRequest<D>,
    network: NetworkChanges,
    awaitTurn: suspend (isResend: Boolean) -> Unit,
    learnFrom: suspend (ApolloResponse<D>) -> Unit,
): Flow<ApolloResponse<D>> = flow {
    var isResend = false
    do {
        awaitTurn(isResend)
        isResend = true
        val answers = proceedUnlessCutOff(request, network)
        answers?.forEach { learnFrom(it) }
        val isLetIn = answers != null && answers.none { it.httpStatus == TOO_MANY_REQUESTS }
        if (isLetIn) answers.forEach { emit(it) }
    } while (!isLetIn)
}
