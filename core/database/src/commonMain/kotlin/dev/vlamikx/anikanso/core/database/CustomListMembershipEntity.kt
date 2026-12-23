// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index

/** Says that a media's Library entry is in the Custom list [listName]. The `viewer` row has the lists and their order. */
@Entity(
    tableName = "custom_list_membership",
    primaryKeys = ["listName", "mediaId"],
    indices = [Index("mediaId")],
    foreignKeys = [ForeignKey(LibraryEntryEntity::class, ["mediaId"], ["mediaId"], onDelete = ForeignKey.CASCADE)],
)
data class CustomListMembershipEntity(val listName: String, val mediaId: Int)
