// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.network.http.DefaultHttpEngine
import com.apollographql.apollo.network.http.HttpEngine
import okhttp3.OkHttpClient
import kotlin.time.Duration
import kotlin.time.toJavaDuration

// Same as on Android.
internal actual fun httpEngineWithOwnConnections(timeout: Duration): HttpEngine {
    val client = OkHttpClient.Builder()
        .connectTimeout(timeout.toJavaDuration())
        .readTimeout(timeout.toJavaDuration())
        .build()
    return object : HttpEngine by DefaultHttpEngine({ client }) {
        override fun close() = client.connectionPool.evictAll()
    }
}
