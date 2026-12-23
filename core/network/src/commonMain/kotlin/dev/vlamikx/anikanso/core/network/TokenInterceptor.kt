// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.exception.DefaultApolloException
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import dev.vlamikx.anikanso.core.common.AppError
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach

/**
 * Sends the Viewer's token to AniList and nowhere else, and reports the one AniList refuses to [tokens] (ADR-0073).
 * Without a token the request goes out as a Guest's does, unless it is [asViewer]: then it isn't sent.
 */
internal class TokenInterceptor(private val tokens: TokenSource) : ApolloInterceptor {

    override fun <D : Operation.Data> intercept(
        request: ApolloRequest<D>,
        chain: ApolloInterceptorChain,
    ): Flow<ApolloResponse<D>> = flow {
        val token = if (request.goesToAniList) request.candidateToken ?: tokens.current() else null
        if (token == null && request.needsViewer) {
            emit(request.refusedWithoutToken())
            return@flow
        }
        val authorized = when (token) {
            null -> request
            else -> request.newBuilder().addHttpHeader("Authorization", "Bearer $token").build()
        }
        emitAll(
            chain.proceed(authorized).onEach { response ->
                when (response.exception?.toAppError()) {
                    is AppError.TokenRefused -> if (token != null) tokens.reportRefused(token)

                    is AppError.Unauthorized ->
                        networkLog.e {
                            "${request.operation.name()} was refused with a 401, sent ${if (token == null) "without" else "with"} a token"
                        }

                    else -> Unit
                }
            },
        )
    }
}

private fun <D : Operation.Data> ApolloRequest<D>.refusedWithoutToken(): ApolloResponse<D> {
    val refusal = DefaultApolloException("There is no token to send ${operation.name()} with", AppError.TokenRefused())
    return ApolloResponse.Builder(operation, requestUuid).exception(refusal).build()
}

internal val ApolloRequest<*>.goesToAniList: Boolean
    get() = url?.let(::Url)?.let { it.protocol == URLProtocol.HTTPS && it.host == ANILIST_HOST } == true

internal const val ANILIST_HOST = "graphql.anilist.co"
