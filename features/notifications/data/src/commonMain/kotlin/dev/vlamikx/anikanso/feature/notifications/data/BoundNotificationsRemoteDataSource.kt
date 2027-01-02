// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** The [NotificationsRemoteDataSource] of this build: the sample one in the Offline sample, else AniList (ADR-0070). */
@ContributesBinding(AppScope::class)
@Inject
internal class BoundNotificationsRemoteDataSource(
    buildInfo: BuildInfo,
    apollo: () -> ApolloNotificationsRemoteDataSource,
    sample: () -> SampleNotificationsRemoteDataSource,
) : NotificationsRemoteDataSource by if (buildInfo.offlineSample) sample() else apollo()
