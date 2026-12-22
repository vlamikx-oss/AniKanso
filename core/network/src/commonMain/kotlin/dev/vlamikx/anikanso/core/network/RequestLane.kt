// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.ApolloCall
import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ExecutionContext
import com.apollographql.apollo.api.Operation
import dev.vlamikx.anikanso.core.common.Lane
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Sends the operation in [lane]. A remote data source's method takes the lane and passes it on, because only its
 * caller knows whether someone waits for the answer (ADR-0073):
 *
 * ```
 * suspend fun media(id: Int, lane: Lane = Lane.Now) = client.query(MediaQuery(id)).inLane(lane).executeForData()
 * ```
 */
fun <D : Operation.Data> ApolloCall<D>.inLane(lane: Lane): ApolloCall<D> = addExecutionContext(RequestLane(lane))

/** The lane, on its way from the call to the throttle. */
internal class RequestLane(lane: Lane) : ExecutionContext.Element {
    override val key: ExecutionContext.Key<*> get() = Key

    private val _lane = MutableStateFlow(lane)
    val lane: StateFlow<Lane> = _lane.asStateFlow()

    /** Moves the request to [Lane.Now], because someone waits for its answer now. */
    fun promote() {
        _lane.value = Lane.Now
    }

    companion object Key : ExecutionContext.Key<RequestLane>
}

/** The request's lane. One that names none goes [Lane.Now]. */
internal val ApolloRequest<*>.requestLane: RequestLane
    get() = executionContext[RequestLane] ?: RequestLane(Lane.Now)
