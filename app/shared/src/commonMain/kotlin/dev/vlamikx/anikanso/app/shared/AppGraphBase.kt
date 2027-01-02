// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import coil3.SingletonImageLoader
import dev.vlamikx.anikanso.core.common.AniListLockout
import dev.vlamikx.anikanso.core.common.Connectivity
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.feature.auth.api.LoginRedirects
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.vlamikx.anikanso.feature.settings.domain.SettingsRepository
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import kotlinx.serialization.modules.SerializersModule
import kotlin.time.Clock

/**
 * What [App] needs from the dependency graph.
 *
 * The graph itself, `AppGraph`, is declared once per platform source set. Metro only sees a platform's own
 * contributions from a graph declared in that platform's source set (ADR-0030).
 *
 * [ViewModelGraph] adds the factory that creates each screen's ViewModel.
 */
interface AppGraphBase : ViewModelGraph {
    /** One per Presentation layer. */
    val entryInstallers: Set<EntryInstaller>

    /** One per `api` Layer. */
    val navKeySerializers: Set<SerializersModule>

    /** Creates the image loader behind every `CoverImage`. */
    val imageLoaderFactory: SingletonImageLoader.Factory

    /** Who is using the app. */
    val session: Session

    /** Takes AniList's redirect at the end of a login, on a platform whose links open the app. */
    val loginRedirects: LoginRedirects

    /** Runs the Syncs, for the triggers that start one. */
    val syncRunner: SyncRunner

    /** Starts the Syncs that nobody asks for. The entry point of each platform starts it. */
    val syncTriggers: SyncTriggers

    /** Runs what goes on by itself while a Viewer is logged in. The entry point of each platform starts it. */
    val backgroundWork: BackgroundWork

    /** What every Feature has to say in a snackbar. */
    val appMessages: AppMessageQueue

    /** The Settings that several Features read, such as whether adult covers are blurred. */
    val deviceSettings: DeviceSettings

    /** The settings the user picked, such as the theme the whole app is drawn in. */
    val settingsRepository: SettingsRepository

    /** The wait AniList asks for after too many requests, which every spinner counts down. */
    val aniListLockout: AniListLockout

    /** Whether there is a network. Made on first use, as it asks the system. */
    val connectivity: () -> Connectivity

    /** The one clock of the app, which that wait ends by. */
    val clock: Clock
}
