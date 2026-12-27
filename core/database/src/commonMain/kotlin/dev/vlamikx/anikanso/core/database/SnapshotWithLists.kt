// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.withWriteTransaction
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.mapValue
import dev.vlamikx.anikanso.core.model.PersonCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * A page of the Catalogue that one request fills, such as a character's: the snapshot called [key], and the first page of
 * each paged list on it, called by its [pagedListLabel]. All of it is fetched again when a part is missing, or was
 * fetched longer than [ttl] ago.
 *
 * Each list goes on through a [CatalogueList] that [starts stored][CatalogueList.startsStored].
 */
class SnapshotWithLists<T : Any>(
    private val key: String,
    private val serializer: KSerializer<T>,
    private val ttl: Duration,
    private val database: AppDatabase,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) {
    private val snapshots = database.snapshotDao()
    private val keys = database.remoteKeyDao()

    /**
     * What is stored, kept fresh with [fetch] as [cached] does. The lists on the page are called [labels]. [fetch] fails
     * with an `AppError`. Each collection counts as someone opening the page.
     */
    fun state(
        labels: List<String>,
        force: Boolean = false,
        fetch: suspend () -> Result<FetchedPageParts<T>>,
    ): Flow<SnapshotState<T>> {
        val snapshot = snapshots.storedSnapshot(key, serializer, dispatchers.default)
        val complete = combine(snapshot, keys.remoteKeys(labels)) { value, lists ->
            if (value == null || lists.size < labels.size) {
                null
            } else {
                Complete(value.value, oldestPart = (lists.map { it.fetchedAt } + value.fetchedAt).min())
            }
        }.distinctUntilChanged()
        val whole = cached(
            row = complete,
            fetchedAt = { it.oldestPart },
            ttl = ttl,
            clock = clock,
            force = force,
            fetch = { fetch().fold(onSuccess = { store(it) }, onFailure = { Result.failure(it) }) },
        )
        // The two read the database apart. A page that is there never shows without what the other one has yet to read.
        return combine(snapshot, whole) { value, state ->
            SnapshotState((state as? Cached.Content)?.value?.snapshot ?: value?.value, state.mapValue {})
        }
            .distinctUntilChanged()
            .onStart {
                databaseAccess {
                    val now = clock.now()
                    snapshots.stampOpened(key, now)
                    labels.forEach { keys.stampUsed(it, now) }
                }.onFailure { log.w(it) { "Stamping a page as opened failed." } }
            }
    }

    /** A page with all its parts. The [oldestPart] tells how old it is. */
    private data class Complete<T>(val snapshot: T, val oldestPart: Instant)

    private suspend fun store(parts: FetchedPageParts<T>): Result<Unit> = databaseAccess {
        val json = withContext(dispatchers.default) { SnapshotJson.encodeToString(serializer, parts.snapshot) }
        val now = clock.now()
        database.withWriteTransaction {
            database.catalogueDao().upsert(people = parts.people)
            snapshots.upsert(SnapshotEntity(key, json, fetchedAt = now, lastOpenedAt = now))
            parts.lists.forEach { (label, page) ->
                database.replaceList(label, page.items, nextPage = if (page.hasNextPage) 2 else null, now)
            }
        }
    }
}

/** What one request brought: the [snapshot], page 1 of each of the [lists] by its label, and cards that go with them. */
class FetchedPageParts<out T>(
    val snapshot: T,
    val lists: Map<String, CataloguePage>,
    val people: List<PersonCard> = emptyList(),
)

/**
 * What there is of a [SnapshotWithLists]. The [value] is there without the lists while those are of a kind that wasn't
 * asked for yet, such as with other voice actors. [whole] has content once every part is stored.
 */
data class SnapshotState<out T>(val value: T?, val whole: Cached<Unit>)

private val log = Logger.withTag("SnapshotWithLists")
