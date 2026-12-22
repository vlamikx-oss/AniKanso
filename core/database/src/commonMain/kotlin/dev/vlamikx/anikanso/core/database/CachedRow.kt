// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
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

/**
 * Shows [row] from Room and keeps it fresh (ADR-0065), for data that is one row. A paged list checks its TTL in its
 * mediator.
 *
 * A collection calls [fetch] once when the row is missing, when its [fetchedAt] is at least [ttl] ago, or with [force],
 * for a pull-to-refresh. It fetches again only when the row it showed is deleted. To refresh again, collect again.
 * [fetch] writes what it gets to Room, where [row] picks it up. A failure never takes the place of a stored row.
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

    fun startFetch() = launch {
        refresh.value = Refresh(running = true)
        val failure = fetch().exceptionOrNull()
            // Fetched, but Room still has nothing to show, such as an adult media while those are hidden.
            ?: AppError.NotFound().takeIf { row.first() == null }
        refresh.value = Refresh(running = false, failure)
    }
    if (due) startFetch()

    var shown: T? = stored
    combine(row, refresh, ::Pair).collect { (value, current) ->
        val idle = !current.running
        when {
            // Deleted while it was shown, as at logout.
            value == null && shown != null && idle -> {
                send(Cached.Loading)
                startFetch()
            }

            // Another write brought a newer row since the fetch failed, so the failure is over.
            value != null && value != shown && idle && current.failure != null -> {
                send(Cached.Content(value, refreshing = false))
                refresh.value = Refresh(running = false)
            }

            value != null -> send(Cached.Content(value, refreshing = current.running, current.failure))

            current.failure != null -> send(Cached.Failed(current.failure))

            // Being fetched, or just written and about to arrive.
            else -> send(Cached.Loading)
        }
        // While a fetch runs, a deleted row is on its way back.
        shown = value
    }
}.distinctUntilChanged()

private data class Refresh(val running: Boolean, val failure: Throwable? = null)

/** A row from the future is stale: the device's clock was ahead when it was fetched, and it could stay for years. */
private fun isFresh(fetchedAt: Instant, ttl: Duration, now: Instant): Boolean =
    now - fetchedAt in Duration.ZERO..<ttl
