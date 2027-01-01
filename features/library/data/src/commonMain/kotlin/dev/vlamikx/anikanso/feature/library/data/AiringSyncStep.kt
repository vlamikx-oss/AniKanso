// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.common.toSyncOutcome
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.data.LibraryRemoteDataSource.Companion.MAX_PAGES
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Keeps when the episodes of the Library's airing anime air, from the start of the Viewer's day to a week from now. So
 * the app knows that one has aired without asking again (ADR-0072, ADR-0075). It runs after the Library's step, which
 * says what airs.
 */
@ContributesIntoSet(AppScope::class)
@Inject
internal class AiringSyncStep(
    private val remote: LibraryRemoteDataSource,
    private val database: AppDatabase,
    private val clock: Clock,
    private val timeZone: TimeZoneProvider,
) : SyncStep {

    override val order: Int = 40

    private val schedule = database.airingScheduleWriteDao()

    override suspend fun run(context: SyncContext): SyncOutcome {
        val now = clock.now()
        val zone = timeZone()
        val today = now.toLocalDateTime(zone).date.atStartOfDayIn(zone)
        val episodes = episodesOf(airingMediaIds(), today, until = now + AHEAD, context.lane)
            .getOrElse { return it.toSyncOutcome() }
        return database.withWriteTransaction {
            // They logged out while AniList was answering.
            if (database.viewerDao().id() != context.viewerId) {
                return@withWriteTransaction SyncOutcome.Rejected(AppError.Unknown())
            }
            // An entry can have gone meanwhile.
            val airing = airingMediaIds().toSet()
            schedule.replace(from = today, keptSince = now - KEPT, episodes.filter { it.mediaId in airing })
            SyncOutcome.Done
        }
    }

    private suspend fun airingMediaIds(): List<Int> = schedule.mediaIds(MediaType.ANIME, Followed, AiringOrSoon)

    private suspend fun episodesOf(
        mediaIds: List<Int>,
        from: Instant,
        until: Instant,
        lane: Lane,
    ): Result<List<AiringScheduleEntity>> {
        val episodes = mutableListOf<AiringScheduleEntity>()
        if (mediaIds.isEmpty()) return Result.success(episodes)
        for (number in 1..MAX_PAGES) {
            val page = remote.airing(mediaIds, from, until, number, lane).getOrElse { return Result.failure(it) }
            episodes += page.episodes
            if (!page.hasNext) break
        }
        return Result.success(episodes)
    }

    private companion object {
        val AHEAD = 7.days

        /** How long an aired episode stays: until a full fetch has the anime's card from after it aired. */
        val KEPT = 1.days

        val Followed = setOf(MediaListStatus.CURRENT, MediaListStatus.REPEATING, MediaListStatus.PLANNING)
        val AiringOrSoon = setOf(MediaStatus.RELEASING, MediaStatus.NOT_YET_RELEASED)
    }
}
