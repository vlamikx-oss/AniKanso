// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.mapValue
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.CountedEntry
import dev.vlamikx.anikanso.core.database.StoredSnapshot
import dev.vlamikx.anikanso.core.database.VIEWER_STATS_KEY
import dev.vlamikx.anikanso.core.database.cached
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.storedSnapshot
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.feature.profile.domain.ProfileRepository
import dev.vlamikx.anikanso.feature.profile.domain.ProfileViewer
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.vlamikx.anikanso.feature.profile.domain.TypeStats
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Instant

/** The Viewer from the row that a Sync keeps, and their Stats from the snapshot that this fills from [remote]. */
@ContributesBinding(AppScope::class)
@Inject
internal class ProfileRepositoryImpl(
    private val remote: ProfileRemoteDataSource,
    private val database: AppDatabase,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) : ProfileRepository {

    override fun viewer(): Flow<ProfileViewer?> = database.viewerDao().viewer().map { viewer ->
        viewer?.run { ProfileViewer(name, avatarMedium, avatarLarge, bannerImage, siteUrl, scoreFormat) }
    }.distinctUntilChanged()

    /**
     * The Stats belong to one Viewer, so another one, or none after a logout, starts over and stops the request. So
     * does another Score format, whose buckets AniList counts anew.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun stats(refresh: Boolean): Flow<Cached<Stats>> =
        database.viewerDao().viewer().map { it?.run { id to scoreFormat } }.distinctUntilChanged()
            .flatMapLatest { viewer ->
                if (viewer == null) flowOf(Cached.Loading) else cachedStats(viewer.second, refresh)
            }.distinctUntilChanged()

    override fun storedStats(): Flow<Stats?> =
        combine(snapshot(), library(), showsAdult()) { row, library, showsAdult ->
            row?.value?.shown(library, showsAdult)
        }.distinctUntilChanged()

    private fun cachedStats(format: ScoreFormat, refresh: Boolean): Flow<Cached<Stats>> =
        combine(cachedSnapshot(format, refresh), library(), showsAdult()) { stats, library, showsAdult ->
            stats.mapValue { it.value.shown(library, showsAdult) }
        }

    private fun library() = database.libraryDao().countedEntries().distinctUntilChanged()

    private fun showsAdult() =
        database.viewerDao().optionValues().map { it.displayAdultContent }.distinctUntilChanged()

    private fun cachedSnapshot(format: ScoreFormat, refresh: Boolean): Flow<Cached<StoredSnapshot<Stats>>> = cached(
        row = snapshot(),
        // Those counted in another Score format are old, however new they are.
        fetchedAt = { if (it.value.scoreFormat == format) it.fetchedAt else Instant.DISTANT_PAST },
        ttl = CacheTtl.Stats,
        clock = clock,
        force = refresh,
        fetch = { remote.stats().map { store(it) } },
    )

    private suspend fun store(fetched: ViewerStats) {
        val json = withContext(dispatchers.default) { Json.encodeToString(fetched.stats) }
        database.statsWriteDao().replace(fetched.viewerId, json, clock.now())
    }

    private fun snapshot(): Flow<StoredSnapshot<Stats>?> =
        database.snapshotDao().storedSnapshot(VIEWER_STATS_KEY, Stats.serializer(), dispatchers.default)
}

/** These Stats as they show: complete with the [library], and with adult tags only when the Viewer [showsAdult]. */
private fun Stats.shown(library: List<CountedEntry>, showsAdult: Boolean): Stats {
    val complete = withSingleTitles(library)
    if (showsAdult) return complete
    return complete.copy(anime = complete.anime.withoutAdultTags(), manga = complete.manga.withoutAdultTags())
}

private fun TypeStats.withoutAdultTags() = copy(tags = tags.filterNot { it.key.isAdult })
