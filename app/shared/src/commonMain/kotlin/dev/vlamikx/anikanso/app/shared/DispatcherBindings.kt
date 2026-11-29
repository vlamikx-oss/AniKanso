// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.DefaultDispatcherProvider
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/**
 * Gives the dependency graph the real coroutine dispatchers. The binding is here because `core:common` is plain
 * Kotlin and knows nothing about the graph.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object DispatcherBindings {

    @Provides
    fun provideDispatcherProvider(): DispatcherProvider = DefaultDispatcherProvider
}
