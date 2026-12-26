// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.Index
import dev.vlamikx.anikanso.core.model.PersonKind
import kotlin.time.Instant

/**
 * One place in a paged list: at [position] of the list called [label] is the media, or the person of that kind, with
 * [id]. What the item looks like is in the `media` or the `person` table, so one that is in several lists looks the
 * same in each.
 */
@Entity(tableName = "paged_list_item", primaryKeys = ["label", "position"], indices = [Index("kind", "id")])
data class PagedListItemEntity(
    val label: String,
    /** Counts from 0, with no gaps. */
    val position: Int,
    val kind: PagedItemKind,
    val id: Int,
    /** JSON for what belongs to the item's place in this list and not to the item, such as a character's role. */
    val edge: String?,
)

/** What an item of a paged list is. The people have the names of [PersonKind], which the queries match them by. */
enum class PagedItemKind { MEDIA, CHARACTER, STAFF, STUDIO }

internal val PersonKind.asPagedItem: PagedItemKind
    get() = when (this) {
        PersonKind.CHARACTER -> PagedItemKind.CHARACTER
        PersonKind.STAFF -> PagedItemKind.STAFF
        PersonKind.STUDIO -> PagedItemKind.STUDIO
    }

/** A media in a paged list. */
data class PagedMedia(@Embedded val media: MediaEntity, val position: Int, val edge: String?)

/** A character, a staff member or a studio in a paged list. */
data class PagedPerson(@Embedded val person: PersonEntity, val position: Int, val edge: String?)

/** When a list was fetched, with one of its first media, or with null when it has none to show. */
data class FirstMedia(val fetchedAt: Instant, @Embedded val media: MediaEntity?)

/**
 * One item of the paged list called [label], which was fetched at [fetchedAt]. AniList has more of it while there is a
 * [nextPage]. It has neither a [media] nor a [person] when the list is empty, or when the media is adult and those are
 * hidden.
 */
data class ListStartRow(
    val label: String,
    val fetchedAt: Instant,
    val nextPage: Int?,
    val edge: String?,
    @Embedded val media: MediaEntity?,
    @Embedded(prefix = "person_") val person: PersonEntity?,
)
