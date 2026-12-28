// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.mapValue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.coroutines.CoroutineContext
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** What a snapshot holds, read back as the [value] it was stored from. */
data class StoredSnapshot<out T>(val value: T, val fetchedAt: Instant)

/**
 * The snapshot called [key], or null when there is none. One that another version of the app stored in a way this one
 * can't read counts as none, so it is fetched again. It is read on [context], which is for work that keeps a processor
 * busy.
 */
fun <T : Any> SnapshotDao.storedSnapshot(
    key: String,
    serializer: DeserializationStrategy<T>,
    context: CoroutineContext,
): Flow<StoredSnapshot<T>?> = snapshot(key)
    // Opening a snapshot changes its row, and nothing that shows.
    .distinctUntilChanged { old, new -> old?.json == new?.json && old?.fetchedAt == new?.fetchedAt }
    .map { row ->
        row?.let { snapshotFromJson(serializer, it.json) }?.let { StoredSnapshot(it, row.fetchedAt) }
    }
    .flowOn(context)

/**
 * One snapshot of the Catalogue, such as a credit page: cached in Room under its [key] as JSON, and fetched whole
 * (ADR-0065). One that was fetched longer than [ttl] ago is fetched again when it's opened. The Viewer's
 * Stats aren't the Catalogue's: `profile` alone writes those.
 */
class CatalogueSnapshot<T : Any>(
    private val key: String,
    private val serializer: KSerializer<T>,
    private val ttl: Duration,
    database: AppDatabase,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) {
    init {
        require(key != VIEWER_STATS_KEY) { "The Viewer's Stats are written through StatsWriteDao" }
    }

    private val snapshots = database.snapshotDao()

    /**
     * What is stored, kept fresh with [fetch] as [cached] does. [fetch] fails with an `AppError`. Each collection counts
     * as someone opening it.
     */
    fun value(force: Boolean = false, fetch: suspend () -> Result<T>): Flow<Cached<T>> = cached(
        row = snapshots.storedSnapshot(key, serializer, dispatchers.default),
        fetchedAt = { it.fetchedAt },
        ttl = ttl,
        clock = clock,
        force = force,
        fetch = { fetch().fold(onSuccess = { store(it) }, onFailure = { Result.failure(it) }) },
    ).map { snapshot -> snapshot.mapValue { it.value } }
        .onStart {
            databaseAccess {
                snapshots.stampOpened(key, clock.now())
            }.onFailure { log.w(it) { "Stamping a snapshot as opened failed." } }
        }

    private suspend fun store(value: T): Result<Unit> = databaseAccess {
        val json = withContext(dispatchers.default) { snapshotToJson(serializer, value) }
        val now = clock.now()
        snapshots.upsert(SnapshotEntity(key, json, fetchedAt = now, lastOpenedAt = now))
    }
}

internal fun <T> snapshotToJson(serializer: KSerializer<T>, value: T): String =
    SnapshotJson.encodeToString(serializer, value)

/** Null for JSON that this version of the app can't read. */
internal fun <T : Any> snapshotFromJson(serializer: DeserializationStrategy<T>, json: String): T? = try {
    SnapshotJson.decodeFromString(serializer, json)
} catch (_: SerializationException) {
    null
}

private val SnapshotJson = Json { ignoreUnknownKeys = true }

private val log = Logger.withTag("CatalogueSnapshot")
