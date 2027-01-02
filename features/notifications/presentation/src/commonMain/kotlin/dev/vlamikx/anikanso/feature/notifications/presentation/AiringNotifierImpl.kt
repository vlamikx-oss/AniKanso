// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.presentation

import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.feature.home.api.HomeKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.notifications.api.NotificationKind
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotification
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier
import dev.vlamikx.anikanso.feature.notifications.domain.AiringNotifier
import dev.vlamikx.anikanso.feature.notifications.domain.LibraryEpisode
import dev.vlamikx.anikanso.feature.notifications.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.notifications.presentation.generated.resources.episode_aired
import dev.vlamikx.anikanso.feature.notifications.presentation.generated.resources.episodes_aired
import dev.vlamikx.anikanso.feature.notifications.presentation.generated.resources.final_episode_aired
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/** Words the Airing notifications, says which screen each opens, and posts them through the platform's [notifier]. */
@ContributesBinding(AppScope::class)
@Inject
internal class AiringNotifierImpl(private val notifier: SystemNotifier) : AiringNotifier {

    override suspend fun postEpisode(episode: LibraryEpisode, isFinal: Boolean, language: TitleLanguage?) =
        notifier.post(
            SystemNotification(
                kind = NotificationKind.Airing,
                key = "${episode.mediaId}-${episode.episode}",
                title = episode.title.shownIn(language),
                text = getString(
                    if (isFinal) Res.string.final_episode_aired else Res.string.episode_aired,
                    episode.episode,
                ),
                cover = episode.cover.large ?: episode.cover.medium,
                isAdult = episode.isAdult,
                target = MediaKey(episode.mediaId),
            ),
        )

    override suspend fun postCombined(episodes: List<LibraryEpisode>, language: TitleLanguage?) = notifier.post(
        SystemNotification(
            kind = NotificationKind.Airing,
            // Of its own, so that it takes the place of no earlier one, which has other titles.
            key = "combined-${episodes.maxOf { it.airingAt }.epochSeconds}",
            title = getPluralString(Res.plurals.episodes_aired, episodes.size, episodes.size),
            text = episodes.map { it.title.shownIn(language) }.distinct().joinToString(),
            cover = null,
            isAdult = false,
            target = HomeKey,
        ),
    )
}
