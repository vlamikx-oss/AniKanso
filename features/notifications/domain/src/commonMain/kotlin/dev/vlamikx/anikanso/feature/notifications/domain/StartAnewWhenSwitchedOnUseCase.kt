// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.domain

import dev.vlamikx.anikanso.core.common.runSuspendCatching
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filter
import kotlin.time.Clock

/**
 * Starts the Airing notifications anew each time the user turns them on, so that what aired before is never posted
 * (ADR-0075). It goes on until it is cancelled.
 */
class StartAnewWhenSwitchedOnUseCase(
    private val switch: AiringSwitch,
    private val repository: NotificationsRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke() = switch.isOn().distinctUntilChanged().dropWhile { it }.filter { it }.collect {
        // If it fails, the mark stays at the last run, and what aired since may post after all.
        runSuspendCatching { repository.setPostedThrough(clock.now()) }
    }
}
