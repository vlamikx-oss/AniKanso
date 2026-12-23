// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlin.time.Instant

/** Where each paged list continues on the server, and how old it is. */
@Dao
interface RemoteKeyDao {

    /** The key of the list called [label], or `null` when none of its pages is cached. */
    @Query("SELECT * FROM remote_keys WHERE label = :label")
    suspend fun remoteKey(label: String): RemoteKeyEntity?

    @Upsert
    suspend fun upsert(key: RemoteKeyEntity)

    /** Records that a screen opened the list at [now]. A list that isn't cached yet gets the time with its first page. */
    @Query("UPDATE remote_keys SET lastUsedAt = :now WHERE label = :label")
    suspend fun stampUsed(label: String, now: Instant)
}
