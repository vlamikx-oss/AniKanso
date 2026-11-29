// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient

/**
 * Puts Coil on the app's Ktor client, so pictures get the same network settings as every other request.
 *
 * The binding is here because it needs both libraries, and only the Composition root may see both: `core:network`
 * has no UI library, and the design system and the Presentation layers have no network library (ADR-0026).
 */
@ContributesTo(AppScope::class)
@BindingContainer
object ImageLoaderBindings {

    /** [httpClient] is lazy, so the client is created for the first picture, not for the first frame. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideImageLoaderFactory(httpClient: Lazy<HttpClient>): SingletonImageLoader.Factory =
        SingletonImageLoader.Factory { context ->
            ImageLoader.Builder(context)
                .components { add(KtorNetworkFetcherFactory(httpClient = { httpClient.value })) }
                .build()
        }
}
