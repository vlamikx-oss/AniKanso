// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** The [CreditsRemoteDataSource] of this build: the sample one in the Offline sample, else AniList (ADR-0070). */
@ContributesBinding(AppScope::class)
@Inject
internal class BoundCreditsRemoteDataSource(
    buildInfo: BuildInfo,
    apollo: () -> ApolloCreditsRemoteDataSource,
    sample: () -> SampleCreditsRemoteDataSource,
) : CreditsRemoteDataSource by if (buildInfo.offlineSample) sample() else apollo()
