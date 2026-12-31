// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.HeartTaps
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/** The taps on every page's heart. `core/ui` knows no Session, so whether that has lapsed comes from here. */
@ContributesTo(AppScope::class)
@BindingContainer
object HeartBindings {

    @Provides
    @SingleIn(AppScope::class)
    fun heartTaps(messages: AppMessages, dispatchers: DispatcherProvider, session: Session): HeartTaps =
        HeartTaps(messages, dispatchers, isLapsed = { session.state.value is SessionState.Lapsed })
}
