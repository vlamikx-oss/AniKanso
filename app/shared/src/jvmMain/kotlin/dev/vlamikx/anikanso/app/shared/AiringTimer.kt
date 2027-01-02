// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.feature.notifications.domain.NextAiringNotificationUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * Posts each Airing notification as its episode airs, while the desktop app runs (ADR-0071, ADR-0075). It stands still
 * while the computer is suspended, so the regular check of [SyncTriggers] posts what it is late for. The Offline sample
 * has no such timer, because it posts nothing.
 */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class)
@Inject
class AiringTimer(
    private val nextAiringNotification: NextAiringNotificationUseCase,
    private val runs: AiringRuns,
    private val buildInfo: BuildInfo,
    private val clock: Clock,
    dispatchers: DispatcherProvider,
) : BackgroundJob {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    override fun start() {
        // It may be running already.
        stop()
        if (buildInfo.offlineSample) return
        scope.launch {
            // Each run moves what comes next, which sets the timer again.
            nextAiringNotification().collectLatest { airingAt ->
                // What is out already waits for the launch's Sync, which knows what the Viewer watched elsewhere meanwhile,
                // or for the check when there is no network.
                if (airingAt == null || airingAt <= clock.now()) return@collectLatest
                delay(airingAt - clock.now())
                runs.run()
            }
        }
    }

    override fun stop() = scope.coroutineContext.cancelChildren()
}
