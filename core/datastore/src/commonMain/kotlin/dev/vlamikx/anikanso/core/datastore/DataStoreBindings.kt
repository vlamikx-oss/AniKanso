// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/**
 * Gives the dependency graph the one [SettingsStore] and the one [SessionStore]. The files come from
 * `PlatformDataStoreBindings`, which only decides where they live and how they are protected.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object DataStoreBindings {

    /** Open for as long as the app runs, and read and written on the I/O dispatcher. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideSettingsStore(file: SettingsFile, dispatchers: DispatcherProvider): SettingsStore =
        openSettingsStore(file, CoroutineScope(dispatchers.io + SupervisorJob()))

    /** Open as long as the settings are. Nothing touches the file before the first read. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideSessionStore(file: SessionFile, dispatchers: DispatcherProvider): SessionStore =
        openSessionStore(file, CoroutineScope(dispatchers.io + SupervisorJob()))
}
