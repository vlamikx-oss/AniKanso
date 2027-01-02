// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.domain

import dev.vlamikx.anikanso.core.common.runSuspendCatching
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.withIndex
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * When [PostAiringNotificationsUseCase] has to run next, for the job or the timer that runs it (ADR-0075): as the next
 * episode airs that the Viewer waits for. It says so now, after each run, and when an episode or the switch changes. A time
 * that has passed means that one is out and not posted yet. It is null when there is nothing to wait for, as while they
 * are switched off.
 *
 * Turning them on starts them anew first, so that what aired before is never posted.
 */
class NextAiringNotificationUseCase(
    private val episodes: LibraryEpisodes,
    private val switch: AiringSwitch,
    private val repository: NotificationsRepository,
    private val clock: Clock,
) {
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    operator fun invoke(): Flow<Instant?> =
        switch.isOn().distinctUntilChanged().withIndex().flatMapLatest { (changes, isOn) ->
            flow {
                if (!isOn) return@flow emit(null)
                // If it fails, the mark stays at the last run, and what aired since may post after all.
                if (changes > 0) runSuspendCatching { repository.setPostedThrough(clock.now()) }
                emitAll(next())
            }
        }

    private fun next(): Flow<Instant?> = combine(episodes.stored(), repository.postedThrough()) { stored, mark ->
        // One that is ahead comes from a clock that was set back since. The next run moves it back too.
        val now = clock.now()
        val postedThrough = mark?.coerceAtMost(now) ?: now
        stored.filter { it.postsAfter(postedThrough) }.minOfOrNull { it.airingAt }
    }
}
