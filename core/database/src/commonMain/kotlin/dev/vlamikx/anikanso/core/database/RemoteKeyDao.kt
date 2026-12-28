// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** Where each paged list continues on the server, and how old it is. */
@Dao
interface RemoteKeyDao {

    /** The key of the list called [label], or `null` when none of its pages is cached. */
    @Query("SELECT * FROM remote_keys WHERE label = :label")
    suspend fun remoteKey(label: String): RemoteKeyEntity?

    /** The keys of the lists called [labels], without those of which no page is cached. */
    @Query("SELECT * FROM remote_keys WHERE label IN (:labels)")
    fun remoteKeys(labels: List<String>): Flow<List<RemoteKeyEntity>>

    @Upsert
    suspend fun upsert(key: RemoteKeyEntity)

    /** Records that a screen opened the list at [now]. A list that isn't cached yet gets the time with its first page. */
    @Query("UPDATE remote_keys SET lastUsedAt = :now WHERE label = :label")
    suspend fun stampUsed(label: String, now: Instant)

    /** Whether anything is cached of the list, adult media included, or its next page is [lastPage] or one before it. */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM paged_list_item WHERE label = :label) " +
            "OR EXISTS(SELECT 1 FROM remote_keys WHERE label = :label AND nextPage <= :lastPage)",
    )
    fun hasItemsOrGoesOn(label: String, lastPage: Int): Flow<Boolean>
}
