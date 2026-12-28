// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlin.time.Instant

/**
 * How far a paged list is cached and how old it is. Its [CatalogueList] or [CatalogueListStarts] writes it in the
 * same transaction as the list's items, so the two always agree.
 */
@Entity(tableName = "remote_keys")
data class RemoteKeyEntity(
    /** Which list this is: its [pagedListLabel]. */
    @PrimaryKey val label: String,
    /** The next page to ask for, or null when the cached ones reach the end of the list. */
    val nextPage: Int?,
    /** When the first page was fetched, which the list's TTL counts from. The later pages may be newer. */
    val fetchedAt: Instant,
    /** When a screen last opened the list. */
    val lastUsedAt: Instant,
)
