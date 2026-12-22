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

    /**
     * [httpClient] is lazy, so the client is created for the first picture, not for the first frame. The cache sizes are
     * Coil's own, and nothing is prefetched (ADR-0077).
     */
    @Provides
    @SingleIn(AppScope::class)
    fun provideImageLoaderFactory(
        httpClient: Lazy<HttpClient>,
        diskCacheSetup: DiskCacheSetup,
    ): SingletonImageLoader.Factory =
        SingletonImageLoader.Factory { context ->
            ImageLoader.Builder(context)
                .components { add(KtorNetworkFetcherFactory(httpClient = { httpClient.value })) }
                .apply(diskCacheSetup::applyTo)
                .build()
        }
}

/** Puts the image loader's disk cache in the platform's place for it. Each platform's source set provides one. */
fun interface DiskCacheSetup {
    fun applyTo(builder: ImageLoader.Builder)
}
