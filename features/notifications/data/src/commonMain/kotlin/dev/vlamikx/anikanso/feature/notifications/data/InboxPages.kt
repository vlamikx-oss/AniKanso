// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.Pager
import androidx.paging.PagingData
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CataloguePaging
import dev.vlamikx.anikanso.core.database.NotificationEntity
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

/** The Inbox as a list that goes on past what a Sync keeps (ADR-0054, ADR-0075). */
@Inject
internal class InboxPages(database: AppDatabase, private val inbox: InboxFetch) {

    private val dao = database.notificationDao()

    /**
     * Every item, the newest first. It starts anew each time older items were dropped, as a Sync does: Paging would go
     * on believing that the old list's end is the new one's.
     */
    // `Pager`'s mediator is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
    @OptIn(ExperimentalPagingApi::class, ExperimentalCoroutinesApi::class)
    fun newestFirst(): Flow<PagingData<NotificationEntity>> = starts().flatMapLatest {
        Pager(CataloguePaging, remoteMediator = InboxMediator(inbox)) { dao.newestFirst() }.flow
    }

    /** Emits at once, and each time the oldest items are gone. */
    private fun starts(): Flow<Unit> = flow {
        emit(Unit)
        var before: Int? = null
        dao.oldestId().collect { oldest ->
            val last = before
            before = oldest
            if (last != null && (oldest == null || oldest > last)) emit(Unit)
        }
    }
}

/**
 * Loads the older items into Room, a page at a time. Opening the list fetches nothing by itself: whoever opens it knows
 * whether the newest ones are due. A refresh that the `Pager` is asked for fetches the first page.
 */
@OptIn(ExperimentalPagingApi::class) // `RemoteMediator`. Every opt-in is allowed where an API needs it (ADR-0014).
private class InboxMediator(private val inbox: InboxFetch) : RemoteMediator<Int, NotificationEntity>() {

    override suspend fun initialize(): InitializeAction = InitializeAction.SKIP_INITIAL_REFRESH

    override suspend fun load(loadType: LoadType, state: PagingState<Int, NotificationEntity>): MediatorResult {
        val ended = when (loadType) {
            LoadType.REFRESH -> inbox.fetchNewest(Lane.Now)

            LoadType.APPEND -> inbox.fetchOlder(Lane.Now)

            // The list starts at the newest item.
            LoadType.PREPEND -> Result.success(true)
        }
        return ended.fold(onSuccess = MediatorResult::Success, onFailure = MediatorResult::Error)
    }
}
