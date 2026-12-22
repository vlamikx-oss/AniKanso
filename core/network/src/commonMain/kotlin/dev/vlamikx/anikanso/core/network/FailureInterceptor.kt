// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.CustomScalarAdapters
import com.apollographql.apollo.api.Error
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.json.jsonReader
import com.apollographql.apollo.api.parseResponse
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Reads the body of an error status, once, and leaves the [AppError][dev.vlamikx.anikanso.core.common.AppError] it
 * means as the exception's cause, where [toAppError] finds it. It runs last, so every other interceptor sees the
 * verdict and none of them has to close the body.
 */
internal object FailureInterceptor : ApolloInterceptor {

    override fun <D : Operation.Data> intercept(
        request: ApolloRequest<D>,
        chain: ApolloInterceptorChain,
    ): Flow<ApolloResponse<D>> = chain.proceed(request).map { response ->
        val failure = response.exception as? ApolloHttpException ?: return@map response
        val adapters = request.executionContext[CustomScalarAdapters] ?: CustomScalarAdapters.Empty
        val appError = failure.toAppError(failure.readErrors(request.operation, adapters))
        response.newBuilder()
            .exception(
                ApolloHttpException(
                    statusCode = failure.statusCode,
                    headers = failure.headers,
                    body = null,
                    message = failure.message.orEmpty(),
                    cause = appError,
                ),
            )
            .build()
    }

    /** The GraphQL errors in the body. None when it's something else, such as a proxy's HTML page, or was cut off. */
    private fun ApolloHttpException.readErrors(operation: Operation<*>, adapters: CustomScalarAdapters): List<Error> =
        body?.jsonReader()?.use { reader ->
            reader.ignoreUnknownKeys(true)
            operation.parseResponse(reader, customScalarAdapters = adapters).errors
        }.orEmpty()
}
