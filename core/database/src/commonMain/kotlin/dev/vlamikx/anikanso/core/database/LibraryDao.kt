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
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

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

    /**
     * The entries of the [type] with this [status], in no order, without the ones that only their Custom lists show.
     * Without [showAdult] the ones of adult media are left out, as everywhere here.
     */
    @Transaction
    @Query(
        """
        SELECT library_entry.* FROM library_entry JOIN media ON media.id = library_entry.mediaId
        WHERE media.type = :type AND (media.isAdult = 0 OR :showAdult)
            AND library_entry.status = :status AND library_entry.hiddenFromStatusLists = 0
        """,
    )
    fun entriesWithStatus(
        type: MediaType,
        status: MediaListStatus,
        showAdult: Boolean,
    ): Flow<List<LibraryEntryWithMedia>>

    /** The entries of the [type] in the Custom list [listName], in no order. */
    @Transaction
    @Query(
        """
        SELECT library_entry.* FROM library_entry JOIN media ON media.id = library_entry.mediaId
            JOIN custom_list_membership ON custom_list_membership.mediaId = library_entry.mediaId
        WHERE media.type = :type AND (media.isAdult = 0 OR :showAdult) AND custom_list_membership.listName = :listName
        """,
    )
    fun entriesInCustomList(type: MediaType, listName: String, showAdult: Boolean): Flow<List<LibraryEntryWithMedia>>

    /** The entries of these media, in no order, whatever their status and lists. */
    @Transaction
    @Query(
        """
        SELECT library_entry.* FROM library_entry JOIN media ON media.id = library_entry.mediaId
        WHERE library_entry.mediaId IN (:mediaIds) AND (media.isAdult = 0 OR :showAdult)
        """,
    )
    fun entriesOf(mediaIds: List<Int>, showAdult: Boolean): Flow<List<LibraryEntryWithMedia>>

    /**
     * The entries of both types with one of these [statuses], and those of the [mediaIds] whatever their status, in no
     * order. It has the ones that only their Custom lists show too.
     */
    @Transaction
    @Query(
        """
        SELECT library_entry.* FROM library_entry JOIN media ON media.id = library_entry.mediaId
        WHERE (library_entry.status IN (:statuses) OR library_entry.mediaId IN (:mediaIds))
            AND (media.isAdult = 0 OR :showAdult)
        """,
    )
    fun entriesWithStatusOrOf(
        statuses: Set<MediaListStatus>,
        mediaIds: Set<Int>,
        showAdult: Boolean,
    ): Flow<List<LibraryEntryWithMedia>>

    /** Whether there is any entry, of either type. */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM library_entry JOIN media ON media.id = library_entry.mediaId
            WHERE media.isAdult = 0 OR :showAdult
        )
        """,
    )
    suspend fun hasEntries(showAdult: Boolean): Boolean

    /** How many entries [entriesWithStatus] has for each status. One without any is missing. */
    @Query(
        """
        SELECT library_entry.status AS status, COUNT(*) AS count
        FROM library_entry JOIN media ON media.id = library_entry.mediaId
        WHERE media.type = :type AND (media.isAdult = 0 OR :showAdult) AND library_entry.hiddenFromStatusLists = 0
        GROUP BY library_entry.status
        """,
    )
    fun statusCounts(type: MediaType, showAdult: Boolean): Flow<List<StatusCount>>

    /** How many entries [entriesInCustomList] has for each Custom list. One without any is missing. */
    @Query(
        """
        SELECT custom_list_membership.listName AS listName, COUNT(*) AS count
        FROM custom_list_membership JOIN media ON media.id = custom_list_membership.mediaId
        WHERE media.type = :type AND (media.isAdult = 0 OR :showAdult)
        GROUP BY custom_list_membership.listName
        """,
    )
    fun customListCounts(type: MediaType, showAdult: Boolean): Flow<List<CustomListCount>>

    /** How far the Library is in step with AniList, or null until it was fetched once. */
    @Query("SELECT * FROM library_sync")
    fun sync(): Flow<LibrarySyncEntity?>

    /** What the search reads of the media [mediaId], or null when it isn't in the Library. */
    @Query("SELECT * FROM library_media WHERE mediaId = :mediaId")
    suspend fun searchRow(mediaId: Int): LibraryMediaEntity?

    /** The genres of the media [mediaId], if it is in the Library. */
    @Query("SELECT genre FROM library_media_genre WHERE mediaId = :mediaId")
    suspend fun genres(mediaId: Int): List<String>

    /** How many entries have a Pending edit, a deleted one too, and since when, leaving out the ones of [except]. */
    @Query(
        """
        SELECT COUNT(DISTINCT mediaId) AS count, MIN(editedAt) AS oldestEditedAt, MAX(editedAt) AS lastEditedAt
        FROM pending_edit WHERE mediaId NOT IN (:except)
        """,
    )
    fun pendingEdits(except: Set<Int> = emptySet()): Flow<PendingEditCount>
}

/** A Library entry, the media it is of, and when each field of its Pending edit was changed. */
data class LibraryEntryWithMedia(
    @Embedded val entry: LibraryEntryEntity,
    @Relation(parentColumns = ["mediaId"], entityColumns = ["id"]) val media: MediaEntity,
    @Relation(
        entity = PendingEditEntity::class,
        parentColumns = ["mediaId"],
        entityColumns = ["mediaId"],
        projection = ["editedAt"],
    )
    val editedAt: List<Instant>,
)

/** The [count] of entries with a [status]. */
data class StatusCount(val status: MediaListStatus, val count: Int)

/** The [count] of entries in the Custom list [listName]. */
data class CustomListCount(val listName: String, val count: Int)

/**
 * The [count] of entries with a Pending edit, and when the fields that wait the longest and the shortest were edited, if
 * any does.
 */
data class PendingEditCount(val count: Int, val oldestEditedAt: Instant?, val lastEditedAt: Instant?)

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

    @Query("DELETE FROM library_media_genre WHERE mediaId IN (:mediaIds)")
    protected abstract suspend fun deleteGenres(mediaIds: List<Int>)

    @Query("DELETE FROM custom_list_membership WHERE mediaId IN (:mediaIds)")
    protected abstract suspend fun deleteMemberships(mediaIds: List<Int>)
}

private const val ROWS_AT_ONCE = 500
