// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Makes the notification channels once a Viewer is logged in, so that Android's settings list them before the first
 * notification. They stay after a logout: what the user chose for them is the device's, as the app's Settings are.
 */
@ContributesIntoSet(AppScope::class)
@Inject
class NotificationChannels(
    private val buildInfo: BuildInfo,
    private val notifier: () -> AndroidNotifier,
    dispatchers: DispatcherProvider,
) : BackgroundJob {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    override fun start() {
        if (!buildInfo.offlineSample) scope.launch { notifier().createChannels() }
    }

    override fun stop() = Unit
}
