// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides

/** The desktop dependency graph. */
@DependencyGraph(AppScope::class)
interface AppGraph : AppGraphBase {

    /** The settings file, where the desktop shell keeps the window's placement (ADR-0057). */
    val settingsStore: SettingsStore

    /** Loads the Chart that the live smoke test asks AniList for. */
    val discoverRepository: DiscoverRepository

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides appDirs: AppDirs, @Provides buildInfo: BuildInfo): AppGraph
    }
}
