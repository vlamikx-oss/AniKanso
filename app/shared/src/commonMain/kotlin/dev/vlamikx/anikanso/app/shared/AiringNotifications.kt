// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.core.common.cancelChildrenAndJoin
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.library.api.AiringEpisodes
import dev.vlamikx.anikanso.feature.notifications.domain.AiringNotifier
import dev.vlamikx.anikanso.feature.notifications.domain.AiringSwitch
import dev.vlamikx.anikanso.feature.notifications.domain.LibraryEpisodes
import dev.vlamikx.anikanso.feature.notifications.domain.NextAiringNotificationUseCase
import dev.vlamikx.anikanso.feature.notifications.domain.NotificationsRepository
import dev.vlamikx.anikanso.feature.notifications.domain.PostAiringNotificationsUseCase
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.ExposeImplBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** Gives the Airing notifications what they need of `library` and `settings`, which they don't see (ADR-0058). */
@ContributesTo(AppScope::class)
@BindingContainer
object AiringNotificationBindings {

    @Provides
    fun libraryEpisodes(airing: AiringEpisodes): LibraryEpisodes = LibraryEpisodes { airing.episodes }

    @Provides
    fun airingSwitch(settings: DeviceSettings): AiringSwitch = AiringSwitch { settings.airingNotifications }

    /** One for the whole app, because its runs wait for each other. */
    @Provides
    @SingleIn(AppScope::class)
    fun postAiringNotifications(
        episodes: LibraryEpisodes,
        switch: AiringSwitch,
        repository: NotificationsRepository,
        notifier: AiringNotifier,
        clock: Clock,
    ): PostAiringNotificationsUseCase = PostAiringNotificationsUseCase(episodes, switch, repository, notifier, clock)

    @Provides
    fun nextAiringNotification(
        episodes: LibraryEpisodes,
        switch: AiringSwitch,
        repository: NotificationsRepository,
        clock: Clock,
    ): NextAiringNotificationUseCase = NextAiringNotificationUseCase(episodes, switch, repository, clock)
}

/**
 * Posts the Airing notifications that are due when no Sync does: for the job or the timer that waits for the next episode,
 * and for the desktop's regular check (ADR-0075). A run goes on though whoever started it stops waiting, since ending it
 * halfway could post an episode twice. Only a logout ends it.
 */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class, binding = binding<ViewerWork>())
@ExposeImplBinding
@Inject
class AiringRuns(
    private val postAiringNotifications: PostAiringNotificationsUseCase,
    private val session: Session,
    dispatchers: DispatcherProvider,
) : ViewerWork {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /** Posts what is due, and returns whether that went well. Without a Viewer logged in nothing is due. */
    suspend fun run(): Boolean {
        var succeeded = true
        scope.launch {
            if (session.awaitState() !is SessionState.LoggedIn) return@launch
            succeeded = runSuspendCatching { postAiringNotifications() }
                .onFailure { log.w(it) { "The Airing notifications that are due couldn't be posted." } }
                .isSuccess
        }.join()
        return succeeded
    }

    override suspend fun cancelRunning() = scope.cancelChildrenAndJoin()
}

private val log = Logger.withTag("AiringNotifications")
