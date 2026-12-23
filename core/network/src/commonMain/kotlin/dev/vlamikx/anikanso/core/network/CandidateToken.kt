// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.ApolloCall
import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ExecutionContext
import com.apollographql.apollo.api.Operation

/**
 * Sends the operation with [token] in place of the stored one, to find out whose it is before anyone is logged in with
 * it (ADR-0069). The answer is about that token, so no other request shares it.
 */
fun <D : Operation.Data> ApolloCall<D>.withCandidateToken(token: String): ApolloCall<D> =
    addExecutionContext(CandidateToken(token))

/** The token of a login being checked, on its way from the call to [TokenInterceptor]. */
private class CandidateToken(val value: String) : ExecutionContext.Element {
    override val key: ExecutionContext.Key<*> get() = Key

    companion object Key : ExecutionContext.Key<CandidateToken>
}

internal val ApolloRequest<*>.candidateToken: String? get() = executionContext[CandidateToken]?.value
