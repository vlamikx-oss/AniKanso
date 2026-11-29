// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.testing

import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.PagingDataEvent
import androidx.paging.PagingDataPresenter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope

/**
 * Shows [pagingData] the way a lazy list does while [test] runs. The test scrolls and retries like a user, and reads
 * what the list shows and its load states.
 *
 * Paging's own `asSnapshot` tells only the items. Use this when the test is about the load states too, such as a
 * failed page and its retry, or when `asSnapshot` falls short: in paging-testing 3.5.3 it fails when a
 * `RemoteMediator`'s refresh fails, or when a refresh shrinks the list.
 *
 * ```
 * showPaged(viewModel.characters) {
 *     runUntilIdle()
 *     scrollToEnd()
 *     runUntilIdle()
 *     assertIs<LoadState.Error>(loadStates.append)
 * }
 * ```
 */
suspend fun <T : Any> TestScope.showPaged(
    pagingData: Flow<PagingData<T>>,
    test: suspend PagedList<T>.() -> Unit,
): Unit = coroutineScope {
    // Not `backgroundScope`: the scheduler doesn't run work that only the background waits for, so the list would
    // never receive a page that the database loads after a change.
    val presenter = object : PagingDataPresenter<T>(coroutineContext) {
        override suspend fun presentPagingDataEvent(event: PagingDataEvent<T>) = Unit
    }
    val presenting = launch { pagingData.collectLatest(presenter::collectFrom) }
    try {
        PagedList(presenter, testScheduler).test()
    } finally {
        presenting.cancel()
    }
}

/** A lazy list that shows paged items, for a test. See [showPaged]. */
class PagedList<T : Any> internal constructor(
    private val presenter: PagingDataPresenter<T>,
    private val scheduler: TestCoroutineScheduler,
) {

    /** What the list shows now. */
    val items: List<T> get() = presenter.snapshot().items

    /** The load states now. Before the first load starts, every one is "not loading". */
    val loadStates: CombinedLoadStates get() = presenter.loadStateFlow.value ?: IdleLoadStates

    /** Waits until the load states match [predicate], and returns them. */
    suspend fun awaitLoadStates(predicate: (CombinedLoadStates) -> Boolean): CombinedLoadStates =
        presenter.loadStateFlow.filterNotNull().first(predicate)

    /** Shows the last item, as a user who scrolls to the end does. Paging then loads the next page. */
    fun scrollToEnd() {
        if (presenter.size > 0) presenter[presenter.size - 1]
    }

    /** Retries the load that failed, as the retry button of a list does. */
    fun retry() = presenter.retry()

    /**
     * Runs everything that waits on the test's dispatcher, so the pages it loads arrive. Work on another thread, such
     * as Apollo's, needs [awaitLoadStates] first.
     */
    // `advanceUntilIdle` has been experimental since kotlinx-coroutines 1.6. Opting in here spares every test.
    @OptIn(ExperimentalCoroutinesApi::class)
    fun runUntilIdle() = scheduler.advanceUntilIdle()
}

private val IdleLoadStates = CombinedLoadStates(
    refresh = LoadState.NotLoading(endOfPaginationReached = false),
    prepend = LoadState.NotLoading(endOfPaginationReached = false),
    append = LoadState.NotLoading(endOfPaginationReached = false),
    source = LoadStates(
        refresh = LoadState.NotLoading(endOfPaginationReached = false),
        prepend = LoadState.NotLoading(endOfPaginationReached = false),
        append = LoadState.NotLoading(endOfPaginationReached = false),
    ),
)
