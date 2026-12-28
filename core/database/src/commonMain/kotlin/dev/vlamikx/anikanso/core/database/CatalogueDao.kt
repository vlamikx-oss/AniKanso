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
import kotlin.time.Instant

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

    /** Stores a media's [card] and its [detail], which one response brought, in one transaction. */
    @Transaction
    open suspend fun upsertDetail(card: MediaCard, detail: MediaDetailEntity) {
        upsert(media = listOf(card))
        upsertDetail(detail)
    }

    @Upsert
    protected abstract suspend fun upsertDetail(detail: MediaDetailEntity)

    @Upsert
    protected abstract suspend fun upsertMedia(media: List<MediaEntity>)

    @Upsert
    protected abstract suspend fun upsertPeople(people: List<PersonEntity>)

    /** The media, or null while it isn't stored, or is adult and [showAdult] is off. */
    @Query("SELECT * FROM media WHERE id = :id AND (isAdult = 0 OR :showAdult)")
    abstract fun media(id: Int, showAdult: Boolean): Flow<MediaEntity?>

    /**
     * The media with its details, by the rules of [media]. The two always come from the same moment, and the details are
     * null until they were fetched.
     */
    @Transaction
    @Query("SELECT * FROM media WHERE id = :id AND (isAdult = 0 OR :showAdult)")
    abstract fun mediaWithDetail(id: Int, showAdult: Boolean): Flow<MediaWithDetail?>

    /** Whether the media is adult, or null while it isn't stored. It is for a page to say why it shows nothing. */
    @Query("SELECT isAdult FROM media WHERE id = :id")
    abstract fun isAdult(id: Int): Flow<Boolean?>

    /** Notes that someone opened the page of the media [at] this time, once it has details. */
    @Query("UPDATE media_detail SET lastOpenedAt = :at WHERE mediaId = :id")
    abstract suspend fun stampOpened(id: Int, at: Instant)

    /** The part [section] of the page of a media, as `StoredMediaSection` keeps it. */
    @Query("SELECT * FROM media_section WHERE mediaId = :mediaId AND section = :section")
    abstract fun mediaSection(mediaId: Int, section: String): Flow<MediaSectionEntity?>

    @Upsert
    abstract suspend fun upsertSection(section: MediaSectionEntity)

    /** The person or studio, or null while it isn't stored. */
    @Query("SELECT * FROM person WHERE kind = :kind AND id = :id")
    abstract fun person(kind: PersonKind, id: Int): Flow<PersonEntity?>
}
