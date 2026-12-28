// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** The stored snapshots, for every `data` Layer. A [CatalogueSnapshot] reads and writes one with its TTL. */
@Dao
interface SnapshotDao {

    /** The snapshot called [key], or null when it was never fetched. */
    @Query("SELECT * FROM snapshot WHERE `key` = :key")
    fun snapshot(key: String): Flow<SnapshotEntity?>

    /** Stores a snapshot of the Catalogue's, which a [CatalogueSnapshot] does. */
    @Upsert
    suspend fun upsert(snapshot: SnapshotEntity)

    /** Records that a screen opened the snapshot at [now]. */
    @Query("UPDATE snapshot SET lastOpenedAt = :now WHERE `key` = :key")
    suspend fun stampOpened(key: String, now: Instant)

    /** The part [section] of the page of a media, which a [StoredMediaSection] reads and writes, or null without one. */
    @Query("SELECT * FROM media_section WHERE mediaId = :mediaId AND section = :section")
    fun section(mediaId: Int, section: String): Flow<MediaSectionEntity?>

    @Upsert
    suspend fun upsertSection(section: MediaSectionEntity)
}

/** Writes the Viewer's Stats, which only `profile` does (`[AF-ARCH-16]`). */
@Dao
interface StatsWriteDao {

    /**
     * Stores the Stats of the Viewer [viewerId], or nothing when someone else is the Viewer by now: a request can end
     * after the logout that wiped their data.
     */
    @Query(
        "INSERT OR REPLACE INTO snapshot (`key`, json, fetchedAt, lastOpenedAt) " +
            "SELECT '$VIEWER_STATS_KEY', :json, :fetchedAt, :fetchedAt " +
            "WHERE EXISTS (SELECT 1 FROM viewer WHERE id = :viewerId)",
    )
    suspend fun replace(viewerId: Int, json: String, fetchedAt: Instant)
}
