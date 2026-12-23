// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.ApolloClient
import dev.vlamikx.anikanso.core.common.AniListLockout
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient
import kotlin.time.Duration.Companion.seconds

/**
 * Gives the dependency graph one Ktor client and one Apollo client, both set up from one [NetworkConfig], and what
 * the throttle of the Apollo client knows: the [ServerClock] and the [AniListLockout].
 */
@ContributesTo(AppScope::class)
@BindingContainer
object NetworkBindings {

    @Provides
    fun provideNetworkConfig(buildInfo: BuildInfo): NetworkConfig = NetworkConfig(
        // The same endpoint is in this module's build file, which downloads the schema from it.
        graphQlUrl = "https://graphql.anilist.co",
        userAgent = "AniKanso",
        timeout = 30.seconds,
        maxRetries = 2,
        retryDelay = 1.seconds,
        logRequests = buildInfo.debug,
        offlineSample = buildInfo.offlineSample,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideHttpClient(config: NetworkConfig): HttpClient = createHttpClient(config)

    @Provides
    @SingleIn(AppScope::class)
    fun provideApolloClient(
        config: NetworkConfig,
        throttle: AniListThrottle,
        tokens: TokenSource,
        reports: ConnectionReports,
        dispatchers: DispatcherProvider,
    ): ApolloClient = createApolloClient(config, throttle, tokens, reports, dispatchers.io)

    @Provides
    fun provideServerClock(throttle: AniListThrottle): ServerClock = throttle

    @Provides
    fun provideAniListLockout(throttle: AniListThrottle): AniListLockout = throttle
}
