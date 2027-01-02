// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.exception.ApolloNetworkException
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach

/** Hears what the requests of an Apollo client tell about the network. The desktop has no other way to know whether AniList can
 * be reached. */
interface ConnectionReports {

    /** AniList answered, though perhaps with an error. */
    fun aniListAnswered()

    /** A request never left the device, or found no way to the server. */
    fun noConnection()

    /** A request got no answer in time, because of the network or because of the server. */
    fun timedOut()
}

/** For Android, which tells about the network by itself, and for tests that don't ask about it. */
object IgnoredReports : ConnectionReports {
    override fun aniListAnswered() = Unit
    override fun noConnection() = Unit
    override fun timedOut() = Unit
}

/**
 * Tells [reports] how each request went. It comes after the throttle, so it hears of every request that was really
 * sent, one that is sent again included.
 */
internal class ConnectionReporter(private val reports: ConnectionReports) : ApolloInterceptor {

    override fun <D : Operation.Data> intercept(
        request: ApolloRequest<D>,
        chain: ApolloInterceptorChain,
    ): Flow<ApolloResponse<D>> = chain.proceed(request).onEach { response ->
        when (val exception = response.exception) {
            null, is ApolloHttpException -> if (request.goesToAniList) reports.aniListAnswered()
            is ApolloNetworkException -> report(exception.cause)
            else -> Unit
        }
    }

    private fun report(cause: Throwable?) {
        when {
            cause == null -> Unit
            cause.meansNoConnection() -> reports.noConnection()
            cause.meansTimeout() -> reports.timedOut()
        }
    }
}
