// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.ApolloCall
import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ExecutionContext
import com.apollographql.apollo.api.Operation

/**
 * Never sends the operation without the Viewer's token: it fails with `AppError.TokenRefused` instead, as it would have
 * a moment before the Session lapsed. It is for what AniList also answers a Guest, but without what is private, so that
 * nobody takes the smaller answer for the whole one (ADR-0073).
 */
fun <D : Operation.Data> ApolloCall<D>.asViewer(): ApolloCall<D> = addExecutionContext(ViewerRequest)

/** Marks a request that needs the token, on its way from the call to [TokenInterceptor]. */
private object ViewerRequest : ExecutionContext.Element, ExecutionContext.Key<ViewerRequest> {
    override val key: ExecutionContext.Key<*> get() = this
}

internal val ApolloRequest<*>.needsViewer: Boolean get() = executionContext[ViewerRequest] != null
