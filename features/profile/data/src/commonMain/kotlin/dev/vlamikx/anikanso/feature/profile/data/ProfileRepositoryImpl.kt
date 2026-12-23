// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.mapValue
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.SnapshotEntity
import dev.vlamikx.anikanso.core.database.VIEWER_STATS_KEY
import dev.vlamikx.anikanso.core.database.cached
import dev.vlamikx.anikanso.feature.profile.domain.ProfileRepository
import dev.vlamikx.anikanso.feature.profile.domain.ProfileViewer
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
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

    /** The Stats belong to one Viewer, so another one, or none after a logout, starts over and stops the request. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun stats(refresh: Boolean): Flow<Cached<Stats>> =
        database.viewerDao().viewer().map { it?.id }.distinctUntilChanged().flatMapLatest { viewerId ->
            if (viewerId == null) flowOf(Cached.Loading) else cachedStats(refresh)
        }.distinctUntilChanged()

    override fun storedStats(): Flow<Stats?> = snapshot().map { it?.stats }

    private fun cachedStats(refresh: Boolean): Flow<Cached<Stats>> = cached(
        row = snapshot(),
        fetchedAt = { it.fetchedAt },
        ttl = CacheTtl.Stats,
        clock = clock,
        force = refresh,
        fetch = { remote.stats().map { store(it) } },
    ).map { row -> row.mapValue { it.stats } }

    private suspend fun store(fetched: ViewerStats) {
        val json = withContext(dispatchers.default) { StatsJson.encodeToString(fetched.stats) }
        database.statsWriteDao().replace(fetched.viewerId, json, clock.now())
    }

    private fun snapshot(): Flow<StoredStats?> = database.snapshotDao().snapshot(VIEWER_STATS_KEY)
        .map { it?.toStoredStats() }
        .distinctUntilChanged()
        .flowOn(dispatchers.default)
}

private data class StoredStats(val stats: Stats, val fetchedAt: Instant)

/** Null for what an older version of the app stored in a way this one can't read, so it counts as never fetched. */
private fun SnapshotEntity.toStoredStats(): StoredStats? = try {
    StoredStats(StatsJson.decodeFromString<Stats>(json), fetchedAt)
} catch (_: SerializationException) {
    null
}

private val StatsJson = Json { ignoreUnknownKeys = true }
