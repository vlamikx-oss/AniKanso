// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.MessageSource
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.ExposeImplBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Work that goes on by itself for the Viewer, such as a job of the system or a timer. Contribute one with
 * `@ContributesIntoSet`, and [BackgroundWork] starts and stops it. What it runs has to check that the Session hasn't
 * lapsed, because a lapse doesn't stop it.
 */
interface BackgroundJob {

    /** Called at each start of the app with a Viewer logged in, and at each login. It may be running already. */
    fun start()

    /** Called when the Viewer becomes a Guest, as at a logout. */
    fun stop()
}

/**
 * The one place that ties background work to the Session (ADR-0069): it starts every [BackgroundJob] once a Viewer is
 * logged in, and stops them when the Viewer becomes a Guest, who has none. After a login it also runs the first Sync. Every
 * [MessageSource] runs all the time.
 *
 * Like [SyncTriggers], it makes what it needs off the main thread, and goes on for as long as the scope it starts in.
 */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class, binding = binding<ViewerWork>())
@ExposeImplBinding
@Inject
class BackgroundWork(
    private val session: Session,
    private val syncRunner: () -> SyncRunner,
    private val jobs: () -> Set<BackgroundJob>,
    private val messageSources: () -> Set<MessageSource>,
    dispatchers: DispatcherProvider,
) : ViewerWork {
    private val appScope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /** Follows the Session from now on. Call it once. */
    fun start(scope: CoroutineScope = appScope) {
        scope.launch { messageSources().forEach { launch { it.postMessages() } } }
        scope.launch {
            var current = session.awaitState()
            if (current is SessionState.LoggedIn) startJobs()
            session.state.collect { next ->
                if (next == current) return@collect
                current = next
                when (next) {
                    is SessionState.LoggedIn -> {
                        startJobs()
                        // Not waited for: a logout meanwhile has to stop the jobs.
                        scope.launch { syncRunner().sync(SyncTrigger.Login) }
                    }

                    // Whoever lapsed can log in again and go on.
                    is SessionState.Lapsed -> Unit

                    // A logout has stopped them itself, before it deletes anything. This is for a start that came late.
                    SessionState.Guest -> stopScheduled()
                }
            }
        }
    }

    override suspend fun stopScheduled() = jobs().forEach(BackgroundJob::stop)

    private fun startJobs() = jobs().forEach(BackgroundJob::start)
}

/** Lets the set of [BackgroundJob]s be empty. */
@ContributesTo(AppScope::class)
interface BackgroundJobBindings {
    @Multibinds(allowEmpty = true)
    fun backgroundJobs(): Set<BackgroundJob>
}
