// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.feature.library.api.AiringEpisodes
import dev.vlamikx.anikanso.feature.notifications.domain.AiringNotifier
import dev.vlamikx.anikanso.feature.notifications.domain.AiringSwitch
import dev.vlamikx.anikanso.feature.notifications.domain.LibraryEpisode
import dev.vlamikx.anikanso.feature.notifications.domain.LibraryEpisodes
import dev.vlamikx.anikanso.feature.notifications.domain.NotificationsRepository
import dev.vlamikx.anikanso.feature.notifications.domain.PostAiringNotificationsUseCase
import dev.vlamikx.anikanso.feature.notifications.domain.SkipEpisodesWhileOffUseCase
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** Gives the Airing notifications what they need of `library` and `settings`, which they don't see (ADR-0058). */
@ContributesTo(AppScope::class)
@BindingContainer
object AiringNotificationBindings {

    @Provides
    fun libraryEpisodes(airing: AiringEpisodes): LibraryEpisodes = LibraryEpisodes {
        airing.episodes.first().map {
            LibraryEpisode(
                mediaId = it.mediaId,
                episode = it.episode,
                airingAt = it.airingAt,
                status = it.status,
                progress = it.progress,
                title = it.title,
                episodes = it.episodes,
                cover = it.cover,
                isAdult = it.isAdult,
            )
        }
    }

    @Provides
    fun airingSwitch(settings: DeviceSettings): AiringSwitch = AiringSwitch { settings.airingNotifications }

    @Provides
    fun postAiringNotifications(
        episodes: LibraryEpisodes,
        switch: AiringSwitch,
        repository: NotificationsRepository,
        notifier: AiringNotifier,
        clock: Clock,
    ): PostAiringNotificationsUseCase = PostAiringNotificationsUseCase(episodes, switch, repository, notifier, clock)

    @Provides
    fun skipEpisodesWhileOff(
        switch: AiringSwitch,
        repository: NotificationsRepository,
        clock: Clock,
    ): SkipEpisodesWhileOffUseCase = SkipEpisodesWhileOffUseCase(switch, repository, clock)
}

/** Watches the switch of the Airing notifications while there is a Viewer. */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class)
@Inject
class AiringSwitchWatch(
    private val skipEpisodesWhileOff: SkipEpisodesWhileOffUseCase,
    dispatchers: DispatcherProvider,
) : BackgroundJob {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    override fun start() {
        // It may be running already.
        stop()
        scope.launch { skipEpisodesWhileOff() }
    }

    override fun stop() = scope.coroutineContext.cancelChildren()
}
