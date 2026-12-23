// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey

/** What the Library's search reads of a media in it. The `media` card has no synonyms, because no list shows them. */
@Entity(
    tableName = "library_media",
    foreignKeys = [ForeignKey(LibraryEntryEntity::class, ["mediaId"], ["mediaId"], onDelete = ForeignKey.CASCADE)],
)
data class LibraryMediaEntity(
    @PrimaryKey val mediaId: Int,
    /** The other names AniList knows it by. */
    val synonyms: List<String>,
    /** The titles and the [synonyms], one per line, folded so that a search ignores case and accents. */
    val searchText: String,
)

/** A genre of a media in the Library, for its filter. The `media` card has them as JSON, which no query filters by. */
@Entity(
    tableName = "library_media_genre",
    primaryKeys = ["mediaId", "genre"],
    foreignKeys = [ForeignKey(LibraryEntryEntity::class, ["mediaId"], ["mediaId"], onDelete = ForeignKey.CASCADE)],
)
data class LibraryMediaGenreEntity(val mediaId: Int, val genre: String)
