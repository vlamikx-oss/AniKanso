// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import dev.vlamikx.anikanso.core.common.Lane

/**
 * Loads the older items of the Inbox into Room, a page at a time, for a `Pager` whose list ends with the stored ones
 * (ADR-0054). Opening the list fetches nothing, because a Sync keeps the newest ones. A refresh that the Pager is asked
 * for fetches the first page.
 */
@OptIn(ExperimentalPagingApi::class) // `RemoteMediator`. Every opt-in is allowed where an API needs it (ADR-0014).
internal class InboxMediator<T : Any>(private val inbox: InboxFetch) : RemoteMediator<Int, T>() {

    override suspend fun initialize(): InitializeAction = InitializeAction.SKIP_INITIAL_REFRESH

    override suspend fun load(loadType: LoadType, state: PagingState<Int, T>): MediatorResult {
        val ended = when (loadType) {
            LoadType.REFRESH -> inbox.fetchNewest(Lane.Now)

            LoadType.APPEND -> inbox.fetchOlder(Lane.Now)

            // The list starts at the newest item.
            LoadType.PREPEND -> Result.success(true)
        }
        return ended.fold(onSuccess = MediatorResult::Success, onFailure = MediatorResult::Error)
    }
}
