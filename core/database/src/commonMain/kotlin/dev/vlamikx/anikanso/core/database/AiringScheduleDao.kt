// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Query
import androidx.room3.Relation
import androidx.room3.Transaction
import androidx.room3.Upsert
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** When the episodes of the Library's anime air, for every `data` Layer. [storedAiring] reads it as of now. */
@Dao
interface AiringScheduleDao {

    /** Every stored episode, in no order. The ones of adult media are there too, because it gives out no card. */
    @Query("SELECT * FROM airing_schedule")
    fun episodes(): Flow<List<AiringScheduleEntity>>

    /**
     * The stored episodes of the media that are in the Library now, in the order they air. Without [showAdult] the ones
     * of adult media are left out.
     */
    @Transaction
    @Query(
        """
        SELECT airing_schedule.* FROM airing_schedule
            JOIN library_entry ON library_entry.mediaId = airing_schedule.mediaId
            JOIN media ON media.id = airing_schedule.mediaId
        WHERE media.isAdult = 0 OR :showAdult
        ORDER BY airing_schedule.airingAt, airing_schedule.mediaId, airing_schedule.episode
        """,
    )
    fun libraryEpisodes(showAdult: Boolean): Flow<List<LibraryEpisodeRow>>
}

/** An episode, and the Library entry and the media it is of. */
data class LibraryEpisodeRow(
    @Embedded val airing: AiringScheduleEntity,
    @Relation(parentColumns = ["mediaId"], entityColumns = ["mediaId"]) val entry: LibraryEntryEntity,
    @Relation(parentColumns = ["mediaId"], entityColumns = ["id"]) val media: MediaEntity,
)

/** Writes the airing schedule, which only `library` does (`[AF-ARCH-16]`). */
@Dao
abstract class AiringScheduleWriteDao {

    /** The media of the [type] in the Library with one of the [statuses] whose own is one of the [mediaStatuses]. */
    @Query(
        """
        SELECT library_entry.mediaId FROM library_entry JOIN media ON media.id = library_entry.mediaId
        WHERE media.type = :type AND library_entry.status IN (:statuses) AND media.status IN (:mediaStatuses)
        """,
    )
    abstract suspend fun mediaIds(
        type: MediaType,
        statuses: Set<MediaListStatus>,
        mediaStatuses: Set<MediaStatus>,
    ): List<Int>

    /**
     * Stores the [episodes] in place of all that the anime [asked] about have at [from] or later, and of all that come
     * after [now]. What another title aired by now stays, and what aired before [keptSince] goes.
     */
    @Transaction
    open suspend fun replace(
        asked: List<Int>,
        from: Instant,
        now: Instant,
        keptSince: Instant,
        episodes: List<AiringScheduleEntity>,
    ) {
        deleteOutside(keptSince, now)
        deleteFrom(from, asked)
        upsert(episodes)
    }

    @Query("DELETE FROM airing_schedule WHERE airingAt < :first OR airingAt > :last")
    protected abstract suspend fun deleteOutside(first: Instant, last: Instant)

    @Query("DELETE FROM airing_schedule WHERE airingAt >= :from AND mediaId IN (:mediaIds)")
    protected abstract suspend fun deleteFrom(from: Instant, mediaIds: List<Int>)

    @Upsert
    abstract suspend fun upsert(episodes: List<AiringScheduleEntity>)
}

/** The DAOs of the airing schedule, which [AppDatabase] has. */
interface AiringScheduleDaos {
    fun airingScheduleDao(): AiringScheduleDao

    fun airingScheduleWriteDao(): AiringScheduleWriteDao
}
