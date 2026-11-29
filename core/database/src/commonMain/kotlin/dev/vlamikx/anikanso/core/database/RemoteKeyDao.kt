// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert

/** Where each paged list continues on the server. */
@Dao
interface RemoteKeyDao {

    /** The key of the list called [label], or `null` when none of its pages is cached. */
    @Query("SELECT * FROM remote_keys WHERE label = :label")
    suspend fun remoteKey(label: String): RemoteKeyEntity?

    @Upsert
    suspend fun upsert(key: RemoteKeyEntity)
}
