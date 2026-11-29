// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * Where a paged list continues on the server: the page to load after the last one that is cached. A Feature's
 * `RemoteMediator` writes it in the same transaction as the page, so the two always agree.
 */
@Entity(tableName = "remote_keys")
data class RemoteKeyEntity(
    /** Which list this is. Each paged list has its own label. */
    @PrimaryKey val label: String,
    /** The next page, or `null` when the cached pages reach the end of the list. */
    val nextPage: Int?,
)
