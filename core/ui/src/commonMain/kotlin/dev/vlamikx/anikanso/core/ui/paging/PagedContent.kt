// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.paging

import androidx.compose.runtime.Immutable
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.ui.LoadFailure

/** What a list that AniList gives in pages shows, by Paging's load states. */
@Immutable
sealed interface PagedContent {
    /** Nothing is stored yet, and it's being fetched. */
    data object Loading : PagedContent

    /** Nothing is stored, and it couldn't be fetched. */
    data class Failed(val failure: LoadFailure) : PagedContent

    /** AniList answered that there is nothing. */
    data object Empty : PagedContent

    /** The items there are, and [end] below the last one. A failed refresh doesn't take them away. */
    data class Items(val end: ListEnd) : PagedContent
}

/** The end of a list that may go on. */
enum class ListEnd { Nothing, LoadingMore, LoadMoreFailed }

/** What a list with [itemCount] items shows. */
fun CombinedLoadStates.toContent(itemCount: Int): PagedContent {
    if (itemCount > 0) return PagedContent.Items(listEnd())
    // The next page counts too: a list whose first items are all hidden goes on by itself.
    val failed = listOf(mediator?.refresh, source.refresh, append).firstNotNullOfOrNull { it as? LoadState.Error }
    return when {
        failed != null -> PagedContent.Failed(LoadFailure.of(failed.error))
        refresh is LoadState.NotLoading && append.endOfPaginationReached -> PagedContent.Empty
        else -> PagedContent.Loading
    }
}

/**
 * What the next page does. An old list is fetched again from its start before AniList is asked for more of it, and
 * Paging holds the next page back until that went well. So once the items on the device have all been read, the end
 * says how that goes.
 */
private fun CombinedLoadStates.listEnd(): ListEnd {
    val waitsForRefresh = source.append.endOfPaginationReached && !append.endOfPaginationReached
    val next = mediator?.append
    return when {
        append is LoadState.Error -> ListEnd.LoadMoreFailed

        // Reading the next items from the device takes no time worth showing.
        next is LoadState.Loading -> ListEnd.LoadingMore

        waitsForRefresh && mediator?.refresh is LoadState.Error -> ListEnd.LoadMoreFailed

        waitsForRefresh && mediator?.refresh is LoadState.Loading -> ListEnd.LoadingMore

        else -> ListEnd.Nothing
    }
}

/** An empty list that is still loading, so that the next list doesn't start out as one that has nothing in it. */
fun <T : Any> nothingYet(): PagingData<T> = PagingData.empty(
    LoadStates(
        refresh = LoadState.Loading,
        prepend = LoadState.NotLoading(endOfPaginationReached = false),
        append = LoadState.NotLoading(endOfPaginationReached = false),
    ),
)
