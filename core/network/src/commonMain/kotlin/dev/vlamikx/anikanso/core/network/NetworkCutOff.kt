// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.Query
import com.apollographql.apollo.exception.ApolloNetworkException
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * Sends [request]. Returns null when it is a query whose answer got lost because the [network] changed under it: it
 * failed after the change, or still has no answer [AnswerTime] later. Without this it would wait for the whole timeout.
 *
 * Anything else is left alone. The server may have done what a mutation asks, though its answer got lost.
 */
internal suspend fun <D : Operation.Data> ApolloInterceptorChain.proceedUnlessCutOff(
    request: ApolloRequest<D>,
    network: NetworkChanges,
): List<ApolloResponse<D>>? {
    if (request.operation !is Query<*>) return proceed(request).toList()
    val sentOn = network.count()
    val answers = proceed(request).toListUnless { network.awaitSettledChange(sentOn) } ?: return null
    val failure = answers.firstNotNullOfOrNull { it.exception as? ApolloNetworkException } ?: return answers
    // The connections of a network that goes may drop just before the next one is announced.
    if (failure.isDroppedConnection()) withTimeoutOrNull(NoticeTime) { network.awaitOtherThan(sentOn) }
    return answers.takeIf { network.count() == sentOn }
}

/** Not for a request that found no network to begin with, whose caller should hear of it at once. */
private fun ApolloNetworkException.isDroppedConnection(): Boolean =
    cause?.let { !it.meansNoConnection() && !it.meansTimeout() } ?: false

/** Returns once the network has changed since [seen] and then stayed the same for [AnswerTime]. */
private suspend fun NetworkChanges.awaitSettledChange(seen: Int) {
    var last = seen
    do {
        awaitOtherThan(last)
        last = count()
    } while (withTimeoutOrNull(AnswerTime) { awaitOtherThan(last) } != null)
}

/** Everything the flow emits, or null when [givesUp] returns first. */
private suspend fun <T> Flow<T>.toListUnless(givesUp: suspend () -> Unit): List<T>? {
    // Not a child of the caller, because looking a host's name up can't be interrupted, so the caller would wait for it.
    val items = CoroutineScope(currentCoroutineContext().minusKey(Job)).async { toList() }
    return try {
        coroutineScope {
            val gaveUp = launch { givesUp() }
            select {
                items.onAwait { it }
                gaveUp.onJoin { null }
            }.also { gaveUp.cancel() }
        }
    } finally {
        items.cancel()
    }
}

/** How long an answer may take after the network changed. The old network often still delivers it. */
private val AnswerTime = 2.seconds

/** How long the next network may take to be announced. Android takes about 30 ms, and the desktop looks every second. */
private val NoticeTime = 1.seconds
