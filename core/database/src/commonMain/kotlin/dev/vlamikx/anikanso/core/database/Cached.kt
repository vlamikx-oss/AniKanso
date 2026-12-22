// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.common.AppError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** What a screen shows of a row that is cached in Room and refreshed from the server. */
sealed interface Cached<out T> {
    /** Nothing is stored yet, and it's being fetched: a spinner. */
    data object Loading : Cached<Nothing>

    /**
     * The stored [value]. [refreshing] is true while a newer one is fetched. When that failed, [failure] says why, and
     * the value stays.
     */
    data class Content<T>(val value: T, val refreshing: Boolean, val failure: Throwable? = null) : Cached<T>

    /** Nothing is stored, and fetching it failed with [failure]: an `AppError`, as [cached]'s `fetch` returns it. */
    data class Failed(val failure: Throwable) : Cached<Nothing>
}

/**
 * Shows [row] from Room and keeps it fresh (ADR-0065), for data that is one row. A paged list checks its TTL in its
 * mediator.
 *
 * Each collection calls [fetch] at most once: when the row is missing, when its [fetchedAt] is at least [ttl] ago, or
 * with [force], for a pull-to-refresh. [fetch] writes what it gets to Room, where [row] picks it up. To refresh again,
 * collect again. A failure never takes the place of a stored row.
 */
fun <T : Any> cached(
    row: Flow<T?>,
    fetchedAt: (T) -> Instant,
    ttl: Duration,
    clock: Clock,
    force: Boolean = false,
    fetch: suspend () -> Result<Unit>,
): Flow<Cached<T>> = channelFlow {
    val stored = row.first()
    val due = force || stored == null || !isFresh(fetchedAt(stored), ttl, clock.now())
    val refresh = MutableStateFlow(Refresh(running = due))
    if (due) {
        launch {
            val failure = fetch().exceptionOrNull()
                // Fetched, but Room still has nothing to show, such as an adult media while those are hidden.
                ?: AppError.NotFound().takeIf { row.first() == null }
            refresh.value = Refresh(running = false, failure)
        }
    }
    combine(row, refresh) { value, (running, failure) ->
        when {
            value != null -> Cached.Content(value, refreshing = running, failure)

            failure != null -> Cached.Failed(failure)

            // Being fetched, or just written and about to arrive.
            else -> Cached.Loading
        }
    }.distinctUntilChanged().collect(::send)
}

private data class Refresh(val running: Boolean, val failure: Throwable? = null)

/** A row from the future is stale: the device's clock was ahead when it was fetched, and it could stay for years. */
private fun isFresh(fetchedAt: Instant, ttl: Duration, now: Instant): Boolean = now - fetchedAt in Duration.ZERO..<ttl
