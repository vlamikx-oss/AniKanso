// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.domain

import dev.vlamikx.anikanso.core.model.LibraryEpisode
import dev.vlamikx.anikanso.core.model.MediaListStatus
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/**
 * Posts the Airing notifications that are due: of each episode that aired since the last run, and within the last day
 * (ADR-0075). It asks nobody but the device. While they are switched off it posts nothing, and what airs then is never
 * posted.
 */
class PostAiringNotificationsUseCase(
    private val episodes: LibraryEpisodes,
    private val switch: AiringSwitch,
    private val repository: NotificationsRepository,
    private val notifier: AiringNotifier,
    private val clock: Clock,
) {
    suspend operator fun invoke() {
        val now = clock.now()
        // A login sets it. Should it be missing, what is already out is no news.
        val postedThrough = repository.postedThrough() ?: now
        if (switch.isOn().first()) {
            val due = episodes.stored().filter {
                it.airingAt > postedThrough && it.airingAt <= now && it.airingAt >= now - Recent && it.isFollowed()
            }
            post(due)
        }
        repository.setPostedThrough(now)
    }

    private suspend fun post(due: List<LibraryEpisode>) {
        if (due.isEmpty()) return
        val language = repository.titleLanguage()
        if (due.size > MAX_AT_ONCE) {
            notifier.postCombined(due, language)
        } else {
            due.forEach { notifier.postEpisode(it, isFinal = it.episode == it.episodes, language) }
        }
    }

    /** Whether the Viewer waits for it: for each new episode of what they watch, and for the premiere of what they plan to. */
    private fun LibraryEpisode.isFollowed(): Boolean = episode > progress && when (status) {
        MediaListStatus.CURRENT, MediaListStatus.REPEATING -> true
        MediaListStatus.PLANNING -> episode == 1
        MediaListStatus.COMPLETED, MediaListStatus.PAUSED, MediaListStatus.DROPPED -> false
    }

    private companion object {
        val Recent = 24.hours

        /** More than these become one. */
        const val MAX_AT_ONCE = 3
    }
}
