// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.domain

import dev.vlamikx.anikanso.core.model.LibraryEpisode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/**
 * Posts the Airing notifications that are due: of each episode that aired since the last run, and within the last day
 * (ADR-0075). It asks nobody but the device. While they are switched off it posts nothing, and what airs then is never
 * posted.
 *
 * One run waits for the other, so a Sync and a timer never post the same episode. That needs all of them to use the same
 * instance.
 */
class PostAiringNotificationsUseCase(
    private val episodes: LibraryEpisodes,
    private val switch: AiringSwitch,
    private val repository: NotificationsRepository,
    private val notifier: AiringNotifier,
    private val clock: Clock,
) {
    private val mutex = Mutex()

    suspend operator fun invoke() = mutex.withLock {
        val now = clock.now()
        // A login sets it. Should it be missing, what is already out is no news.
        val postedThrough = repository.postedThrough().first() ?: now
        if (switch.isOn().first()) {
            val due = episodes.stored().first().filter {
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

    private companion object {
        val Recent = 24.hours

        /** More than these become one. */
        const val MAX_AT_ONCE = 3
    }
}
