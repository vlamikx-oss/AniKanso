// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonKind
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** The Viewer's Favourites in their order, for every `data` Layer. */
@Dao
interface FavouriteDao {

    /** The first [limit] favourite media of the [type], or all of them. Without [showAdult] the adult ones are left out. */
    @Query(
        """
        SELECT media.* FROM favourite JOIN media ON media.id = favourite.id
        WHERE favourite.kind = :type AND (media.isAdult = 0 OR :showAdult)
        ORDER BY favourite.position LIMIT :limit
        """,
    )
    fun media(type: MediaType, showAdult: Boolean, limit: Int = NO_LIMIT): Flow<List<MediaEntity>>

    /** The favourite characters, staff or studios. */
    @Query(
        """
        SELECT person.* FROM favourite JOIN person ON person.kind = favourite.kind AND person.id = favourite.id
        WHERE favourite.kind = :kind ORDER BY favourite.position
        """,
    )
    fun people(kind: PersonKind): Flow<List<PersonEntity>>

    /** When the Favourites of the [kind] were last fetched, or null until all of them were. */
    @Query("SELECT fetchedAt FROM favourite_sync WHERE kind = :kind")
    fun fetchedAt(kind: FavouriteKind): Flow<Instant?>

    /** The same for each kind that was fetched. */
    @Query("SELECT * FROM favourite_sync")
    suspend fun syncs(): List<FavouriteSyncEntity>

    /** Whether the [id] is one of the [kind], now and each time that changes. */
    @Query("SELECT EXISTS(SELECT 1 FROM favourite WHERE kind = :kind AND id = :id)")
    fun isFavourite(kind: FavouriteKind, id: Int): Flow<Boolean>

    /** All those of the [kind] in their order, adult media too. */
    @Query("SELECT id FROM favourite WHERE kind = :kind ORDER BY position")
    suspend fun ids(kind: FavouriteKind): List<Int>

    /** How many there are of the [kind], adult media too. */
    @Query("SELECT COUNT(*) FROM favourite WHERE kind = :kind")
    suspend fun count(kind: FavouriteKind): Int
}

/** Writes the Viewer's Favourites, which only `profile` does (`[AF-ARCH-16]`). */
@Dao
abstract class FavouriteWriteDao {

    /**
     * Stores the [ids] as the Favourites of the [kind], in this order and in place of the ones it had. They are all of
     * them, as of [fetchedAt]. When that is null, they are the first ones, or the Viewer changed the ones it had, and it
     * stays as it was when all were fetched.
     */
    @Transaction
    open suspend fun replace(kind: FavouriteKind, ids: List<Int>, fetchedAt: Instant?) {
        delete(kind)
        insert(ids.mapIndexed { position, id -> FavouriteEntity(kind, id, position) })
        fetchedAt?.let { upsertSync(FavouriteSyncEntity(kind, it)) }
    }

    @Query("DELETE FROM favourite WHERE kind = :kind")
    protected abstract suspend fun delete(kind: FavouriteKind)

    @Insert
    protected abstract suspend fun insert(favourites: List<FavouriteEntity>)

    @Upsert
    protected abstract suspend fun upsertSync(sync: FavouriteSyncEntity)
}

/** The DAOs of the Favourites, which [AppDatabase] has. */
interface FavouriteDaos {
    fun favouriteDao(): FavouriteDao

    fun favouriteWriteDao(): FavouriteWriteDao
}

/** The part of [SessionDataDao] that deletes the Favourites. */
abstract class FavouriteDeletes {
    @Query("DELETE FROM favourite")
    protected abstract suspend fun deleteFavourites()

    @Query("DELETE FROM favourite_sync")
    protected abstract suspend fun deleteFavouriteSyncs()
}

/** What SQLite takes for no limit at all. */
private const val NO_LIMIT = -1
