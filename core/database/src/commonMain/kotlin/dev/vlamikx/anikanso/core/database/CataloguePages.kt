// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.Pager
import androidx.paging.PagingData
import androidx.paging.PagingSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transformLatest

/** The whole list, a page at a time, read from [source]. [onRefreshed] is as for [CatalogueList.mediator]. */
// `Pager`'s mediator is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalPagingApi::class)
fun <T : Any> CatalogueList.pages(
    onRefreshed: (failure: Throwable?) -> Unit,
    source: () -> PagingSource<Int, T>,
): Flow<PagingData<T>> = Pager(CataloguePaging, remoteMediator = mediator(onRefreshed), pagingSourceFactory = source)
    .flow

/**
 * The [pages] of a list that [starts stored][CatalogueList.startsStored], once it does, and anew each time its first page
 * is stored again. That went past Paging, which would go on believing that the old list's end is the new one's.
 */
@OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
fun <T : Any> CatalogueList.pagesOnceStored(source: () -> PagingSource<Int, T>): Flow<PagingData<T>> =
    storedAt.flatMapLatest { at ->
        if (at == null) flowOf(PagingData.empty(StillLoading)) else pages(onRefreshed = {}, source)
    }

/**
 * The [pages] of the list with or without adult media, whichever [showAdult] says. A screen keeps the items it has until
 * other ones are read, so when adult media are turned off, an empty list first takes theirs away.
 */
@OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`.
fun <T : Any> pagesByAdult(
    showAdult: Flow<Boolean>,
    pages: (showAdult: Boolean) -> Flow<PagingData<T>>,
): Flow<PagingData<T>> = flow {
    var hadAdult = false
    val lists = showAdult.transformLatest { hasAdult ->
        if (hadAdult && !hasAdult) emit(PagingData.empty(StillLoading))
        hadAdult = hasAdult
        emitAll(pages(hasAdult))
    }
    emitAll(lists)
}

/** So that the empty list of [PagingData.empty] doesn't read as one that has nothing in it. */
private val StillLoading = LoadStates(
    refresh = LoadState.Loading,
    prepend = LoadState.NotLoading(endOfPaginationReached = false),
    append = LoadState.NotLoading(endOfPaginationReached = false),
)
