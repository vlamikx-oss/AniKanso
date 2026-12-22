// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Relation
import androidx.room3.Transaction
import androidx.room3.Upsert
import dev.vlamikx.anikanso.core.model.MediaType
import kotlinx.coroutines.flow.Flow

/**
 * The Viewer's Library, for every `data` Layer. Every query that gives out entries joins `media` and takes `showAdult`,
 * as [CatalogueDao]'s do.
 */
@Dao
interface LibraryDao {

    /** The entries of the [type], in no order. Without [showAdult] the ones of adult media are left out. */
    @Transaction
    @Query(
        """
        SELECT library_entry.* FROM library_entry JOIN media ON media.id = library_entry.mediaId
        WHERE media.type = :type AND (media.isAdult = 0 OR :showAdult)
        """,
    )
    fun entries(type: MediaType, showAdult: Boolean): Flow<List<LibraryEntryWithMedia>>

    /** How far the Library is in step with AniList, or null until it was fetched once. */
    @Query("SELECT * FROM library_sync")
    fun sync(): Flow<LibrarySyncEntity?>
}

/** A Library entry and the media it is of. */
data class LibraryEntryWithMedia(
    @Embedded val entry: LibraryEntryEntity,
    @Relation(parentColumns = ["mediaId"], entityColumns = ["id"]) val media: MediaEntity,
)

/** Everything the Library's tables hold about one [entry]. Its media's card goes to [CatalogueDao.upsert]. */
data class LibraryEntryRows(
    val entry: LibraryEntryEntity,
    val media: LibraryMediaEntity,
    val genres: Set<String>,
    /** The names of the Custom lists it is in. */
    val customLists: Set<String>,
)

/** Writes the Library's tables, which only `library` does (`[AF-ARCH-16]`). */
@Dao
abstract class LibraryWriteDao {

    /** Stores the [entries], each with its genres and Custom lists in place of the ones it had. */
    @Transaction
    open suspend fun upsert(entries: List<LibraryEntryRows>) {
        // SQLite takes only so many values in one statement, and a Library has no limit.
        for (some in entries.chunked(ROWS_AT_ONCE)) {
            val mediaIds = some.map { it.entry.mediaId }
            deleteGenres(mediaIds)
            deleteMemberships(mediaIds)
            upsertEntries(some.map { it.entry })
            upsertMedia(some.map { it.media })
            insertGenres(some.flatMap { row -> row.genres.map { LibraryMediaGenreEntity(row.entry.mediaId, it) } })
            insertMemberships(
                some.flatMap { row -> row.customLists.map { CustomListMembershipEntity(it, row.entry.mediaId) } },
            )
        }
    }

    /** Deletes the entries of these media, and what the Library kept about each. */
    @Transaction
    open suspend fun delete(mediaIds: Collection<Int>) {
        for (some in mediaIds.chunked(ROWS_AT_ONCE)) {
            deleteGenres(some)
            deleteMemberships(some)
            deleteMedia(some)
            deleteEntries(some)
        }
    }

    /** The media of every entry, adult ones too: a Sync compares them with AniList's, and no screen shows them. */
    @Query("SELECT mediaId FROM library_entry")
    abstract suspend fun mediaIds(): List<Int>

    @Upsert
    abstract suspend fun setSync(sync: LibrarySyncEntity)

    @Upsert
    protected abstract suspend fun upsertEntries(entries: List<LibraryEntryEntity>)

    @Upsert
    protected abstract suspend fun upsertMedia(media: List<LibraryMediaEntity>)

    @Insert
    protected abstract suspend fun insertGenres(genres: List<LibraryMediaGenreEntity>)

    @Insert
    protected abstract suspend fun insertMemberships(memberships: List<CustomListMembershipEntity>)

    @Query("DELETE FROM library_entry WHERE mediaId IN (:mediaIds)")
    protected abstract suspend fun deleteEntries(mediaIds: List<Int>)

    @Query("DELETE FROM library_media WHERE mediaId IN (:mediaIds)")
    protected abstract suspend fun deleteMedia(mediaIds: List<Int>)

    @Query("DELETE FROM library_media_genre WHERE mediaId IN (:mediaIds)")
    protected abstract suspend fun deleteGenres(mediaIds: List<Int>)

    @Query("DELETE FROM custom_list_membership WHERE mediaId IN (:mediaIds)")
    protected abstract suspend fun deleteMemberships(mediaIds: List<Int>)
}

private const val ROWS_AT_ONCE = 500
