// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.failureOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Shows [row] from Room and keeps it fresh (ADR-0065), for data that is one row. A paged list goes
 * through its [CatalogueList], and the starts of several from one request through [CatalogueListStarts].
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
    combine(row, refresh, ::Pair).collect { (value, latest) ->
        // Something other than the fetch changed the row, so how the last fetch ended no longer matters.
        val changedSince = !latest.running && value != shown
        val current = if (changedSince) Refresh(running = false).also { refresh.value = it } else latest
        // Deleted while it was shown, as at logout.
        if (changedSince && value == null) startFetch()
        send(stateOf(value, current))
        shown = value
    }
}.distinctUntilChanged()

private data class Refresh(val running: Boolean, val failure: Throwable? = null)

private fun <T : Any> stateOf(value: T?, refresh: Refresh): Cached<T> = when {
    value != null -> Cached.Content(value, refresh.running, refresh.failure)

    refresh.failure != null -> Cached.Failed(refresh.failure)

    // Being fetched, or just written and about to arrive.
    else -> Cached.Loading
}

/**
 * Keeps the last failure with content that is [incomplete][isIncomplete]. [cached] lets go of it when something else
 * changes the row, such as a Sync, and nothing would say then that the rest isn't on its way.
 */
fun <T : Any> Flow<Cached<T>>.keepFailureWhile(isIncomplete: (T) -> Boolean): Flow<Cached<T>> = flow {
    var failure: Throwable? = null
    collect { state ->
        val lacksReason = state is Cached.Content && !state.refreshing && isIncomplete(state.value)
        val shown = if (lacksReason) state.copy(failure = state.failure ?: failure) else state
        failure = shown.failureOrNull()
        emit(shown)
    }
}

/**
 * Whether what was fetched at [fetchedAt] is younger than its [ttl]. A row from the future is stale: the device's clock
 * was ahead when it was fetched, and it could stay for years.
 */
fun isFresh(fetchedAt: Instant, ttl: Duration, now: Instant): Boolean = now - fetchedAt in Duration.ZERO..<ttl
