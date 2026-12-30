// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import dev.vlamikx.anikanso.core.model.FavouriteKind
import kotlin.time.Instant

/**
 * One of the Viewer's Favourites. Its card is in `media` or `person`, whose type or kind has the same name as [kind].
 * AniList's ids overlap between the kinds, so the key is both.
 */
@Entity(tableName = "favourite", primaryKeys = ["kind", "id"])
data class FavouriteEntity(
    val kind: FavouriteKind,
    val id: Int,
    /** Its place among those of its kind, from 0 and without gaps. */
    val position: Int,
)

/** When all the Favourites of a [kind] were last fetched. A kind that never was has no row, but may have the first ones. */
@Entity(tableName = "favourite_sync")
data class FavouriteSyncEntity(@PrimaryKey val kind: FavouriteKind, val fetchedAt: Instant)
