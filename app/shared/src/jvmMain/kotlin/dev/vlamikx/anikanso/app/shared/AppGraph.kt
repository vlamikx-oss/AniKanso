// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import dev.vlamikx.anikanso.feature.auth.api.KeyringPrompts
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides

/** The desktop dependency graph. */
@DependencyGraph(AppScope::class)
interface AppGraph : AppGraphBase {

    /** The settings file, where the desktop shell keeps the window's placement (ADR-0057). */
    val settingsStore: SettingsStore

    /** Holds the Viewer's edits that wait to be sent, which the desktop shell sends before it exits. */
    val libraryOutbox: LibraryOutbox

    /** Loads the Chart that the live smoke test asks AniList for. */
    val discoverRepository: DiscoverRepository

    /** Lets the keyring's prompts open once the window is there (ADR-0069). */
    val keyringPrompts: KeyringPrompts

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides appDirs: AppDirs,
            @Provides buildInfo: BuildInfo,
            /** Null with no session bus and in the Offline sample, which then post no notifications (ADR-0071). */
            @Provides instance: RunningInstance?,
        ): AppGraph
    }
}
