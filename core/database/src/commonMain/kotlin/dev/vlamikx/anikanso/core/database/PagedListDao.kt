// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.paging.PagingSource
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/**
 * Which cards are in each paged list, in order. A list is named by its [pagedListLabel] and written by its
 * [CatalogueList], or by the [CatalogueListStarts] it is one of, alone.
 */
@Dao
interface PagedListDao {

    /** The media of a list. Adult ones are left out unless [showAdult], as in every query for cards. */
    @Query(
        """
        SELECT media.*, item.position AS position, item.edge AS edge
        FROM paged_list_item AS item JOIN media ON media.id = item.id
        WHERE item.label = :label AND item.kind = 'MEDIA' AND (media.isAdult = 0 OR :showAdult)
        ORDER BY item.position
        """,
    )
    fun media(label: String, showAdult: Boolean): PagingSource<Int, PagedMedia>

    /** The characters, staff or studios of a list. */
    @Query(
        """
        SELECT person.*, item.position AS position, item.edge AS edge
        FROM paged_list_item AS item JOIN person ON person.kind = item.kind AND person.id = item.id
        WHERE item.label = :label
        ORDER BY item.position
        """,
    )
    fun people(label: String): PagingSource<Int, PagedPerson>

    /** The first [count] media of a list, or one row without a media when it has none. Empty until it is fetched. */
    @Query(
        """
        SELECT remote_keys.fetchedAt AS fetchedAt, media.*
        FROM remote_keys
        LEFT JOIN paged_list_item AS item ON item.label = remote_keys.label AND item.kind = 'MEDIA'
            AND item.id IN (SELECT id FROM media WHERE isAdult = 0 OR :showAdult)
        LEFT JOIN media ON media.id = item.id
        WHERE remote_keys.label = :label
        ORDER BY item.position
        LIMIT :count
        """,
    )
    fun firstMedia(label: String, count: Int, showAdult: Boolean): Flow<List<FirstMedia>>

    /**
     * The first [count] items cached of each of the lists called [labels], in their order, all from the same moment. A list that isn't cached
     * has no row, and one without items has one.
     */
    @Query(
        """
        SELECT remote_keys.label AS label, remote_keys.fetchedAt AS fetchedAt, remote_keys.nextPage AS nextPage,
            item.edge AS edge, media.*,
            person.kind AS person_kind, person.id AS person_id, person.nameFirst AS person_nameFirst,
            person.nameMiddle AS person_nameMiddle, person.nameLast AS person_nameLast,
            person.nameFull AS person_nameFull, person.nameNative AS person_nameNative,
            person.imageMedium AS person_imageMedium, person.imageLarge AS person_imageLarge
        FROM remote_keys
        LEFT JOIN (
            SELECT listed.*, ROW_NUMBER() OVER (PARTITION BY listed.label ORDER BY listed.position) AS place
            FROM paged_list_item AS listed
            WHERE listed.label IN (:labels) AND (listed.kind != 'MEDIA' OR EXISTS(
                SELECT 1 FROM media WHERE media.id = listed.id AND (media.isAdult = 0 OR :showAdult)
            ))
        ) AS item ON item.label = remote_keys.label AND item.place <= :count
        LEFT JOIN media ON item.kind = 'MEDIA' AND media.id = item.id
        LEFT JOIN person ON person.kind = item.kind AND person.id = item.id
        WHERE remote_keys.label IN (:labels)
        ORDER BY remote_keys.label, item.position
        """,
    )
    fun starts(labels: List<String>, count: Int, showAdult: Boolean): Flow<List<ListStartRow>>

    /** Whether a list has anything to show. Adult media don't count unless [showAdult]. */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM paged_list_item AS item
            LEFT JOIN media ON item.kind = 'MEDIA' AND media.id = item.id
            WHERE item.label = :label AND (item.kind != 'MEDIA' OR media.isAdult = 0 OR :showAdult)
        )
        """,
    )
    suspend fun showsAnything(label: String, showAdult: Boolean): Boolean

    /** The position after the last item of a list. */
    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM paged_list_item WHERE label = :label")
    suspend fun nextPosition(label: String): Int

    /** The last item of a list, or null when it has none. */
    @Query("SELECT * FROM paged_list_item WHERE label = :label ORDER BY position DESC LIMIT 1")
    suspend fun lastItem(label: String): PagedListItemEntity?

    /** Those items of a list that have one of [ids], whatever their kind. */
    @Query("SELECT * FROM paged_list_item WHERE label = :label AND id IN (:ids)")
    suspend fun itemsWithIds(label: String, ids: List<Int>): List<PagedListItemEntity>

    @Insert
    suspend fun insert(items: List<PagedListItemEntity>)

    @Update
    suspend fun update(items: List<PagedListItemEntity>)

    @Query("DELETE FROM paged_list_item WHERE label = :label")
    suspend fun delete(label: String)
}
