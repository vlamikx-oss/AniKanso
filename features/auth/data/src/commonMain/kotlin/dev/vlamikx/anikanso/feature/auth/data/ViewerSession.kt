// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.network.TokenSource
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding

/** The Session and the token behind it. One object is both, so a refused token and a lapsed Session never disagree. */
internal interface ViewerSession :
    Session,
    TokenSource

/** The [ViewerSession] of this build: the sample one in the Offline sample, else the [TokenStore] (ADR-0070). */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<Session>())
@ContributesBinding(AppScope::class, binding = binding<TokenSource>())
@Inject
internal class BoundViewerSession(buildInfo: BuildInfo, stored: () -> TokenStore, sample: () -> SampleSession) :
    ViewerSession by if (buildInfo.offlineSample) sample() else stored()
