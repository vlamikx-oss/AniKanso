// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.exception.DefaultApolloException
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Refuses every request to [server] with `[AF-NET-02]`. The Offline sample puts it first on each client, so a Feature that
 * forgets its sample binding fails instead of calling AniList or AnimeThemes.moe (ADR-0070). The refusal is logged too, because a screen shows it
 * as any other failure.
 */
internal class SampleRefusal(private val server: String) : ApolloInterceptor {

    override fun <D : Operation.Data> intercept(
        request: ApolloRequest<D>,
        chain: ApolloInterceptorChain,
    ): Flow<ApolloResponse<D>> = flow {
        val message = "[AF-NET-02] the Offline sample sent ${request.operation.name()} to $server, at the Feature's " +
            "remote data source. Fix: bind the Feature's sample remote data source, as features/AGENTS.md shows. " +
            "Why: docs/adr/0070-offline-sample-on-invented-data.md"
        networkLog.e { message }
        val refusal = DefaultApolloException(message)
        emit(ApolloResponse.Builder(request.operation, request.requestUuid).exception(refusal).build())
    }
}
