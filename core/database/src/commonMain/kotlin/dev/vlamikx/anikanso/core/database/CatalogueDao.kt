// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import kotlinx.coroutines.flow.Flow

/**
 * The card tables every Feature shares (ADR-0065, ADR-0067). A `data` Layer writes each media and person it fetched
 * with [upsert], and every screen shows them from here, offline too.
 *
 * Every query that gives out media takes `showAdult` and leaves adult media out without it, so turning adult content
 * off hides them at once.
 */
@Dao
abstract class CatalogueDao {

    /**
     * Stores the cards that a response brought, in one transaction. A row that exists is updated in place, never
     * deleted, so nothing that refers to it is lost. When [media] or [people] has a card twice, the last one stays.
     */
    @Transaction
    open suspend fun upsert(media: List<MediaCard> = emptyList(), people: List<PersonCard> = emptyList()) {
        upsertMedia(media.map(MediaCard::toEntity))
        upsertPeople(people.map(PersonCard::toEntity))
    }

    @Upsert
    protected abstract suspend fun upsertMedia(media: List<MediaEntity>)

    @Upsert
    protected abstract suspend fun upsertPeople(people: List<PersonEntity>)

    /** The media, or null while it isn't stored, or is adult and [showAdult] is off. */
    @Query("SELECT * FROM media WHERE id = :id AND (isAdult = 0 OR :showAdult)")
    abstract fun media(id: Int, showAdult: Boolean): Flow<MediaEntity?>

    /** The person or studio, or null while it isn't stored. */
    @Query("SELECT * FROM person WHERE kind = :kind AND id = :id")
    abstract fun person(kind: PersonKind, id: Int): Flow<PersonEntity?>
}
