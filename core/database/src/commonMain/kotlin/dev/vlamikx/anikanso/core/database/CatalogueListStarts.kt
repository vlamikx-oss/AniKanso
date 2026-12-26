// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.withWriteTransaction
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.mapValue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * The starts of several paged lists that one request brings, such as the sections of Media details. Each is the first
 * page of the [CatalogueList] with its label, so that one opens without fetching it again.
 *
 * [labels] are [pagedListLabel]s. All of the lists are fetched again when one of them is missing, or was fetched longer
 * than [ttl] ago.
 */
class CatalogueListStarts(
    private val labels: List<String>,
    private val ttl: Duration,
    private val database: AppDatabase,
    private val clock: Clock,
) {
    private val lists = database.pagedListDao()
    private val keys = database.remoteKeyDao()

    /**
     * The first [count] items of each list by its label, kept fresh with [fetch] as [cached] does. A list that isn't
     * stored is left out, and one with nothing in it is empty. While one is left out, the reason why it couldn't be
     * fetched stays. [fetch] gives page 1 of every list, or fails with an `AppError`.
     */
    fun items(
        count: Int,
        showAdult: Boolean,
        force: Boolean = false,
        fetch: suspend () -> Result<Map<String, CataloguePage>>,
    ): Flow<Cached<Map<String, CatalogueListStart>>> = cached(
        row = lists.starts(labels, showAdult).map { rows -> rows.toStarts(count).ifEmpty { null } }
            .distinctUntilChanged(),
        // One that is missing makes all of them due.
        fetchedAt = { starts -> labels.minOf { starts[it]?.fetchedAt ?: Instant.DISTANT_PAST } },
        ttl = ttl,
        clock = clock,
        force = force,
        fetch = { fetch().fold(onSuccess = { store(it) }, onFailure = { Result.failure(it) }) },
    ).keepFailureWhile { it.size < labels.size }
        .map { starts -> starts.mapValue { byLabel -> byLabel.mapValues { it.value.start } } }
        .onStart {
            databaseAccess {
                labels.forEach { keys.stampUsed(it, clock.now()) }
            }.onFailure { log.w(it) { "Stamping lists as used failed." } }
        }

    private suspend fun store(pages: Map<String, CataloguePage>): Result<Unit> = databaseAccess {
        val now = clock.now()
        database.withWriteTransaction {
            pages.forEach { (label, page) ->
                database.replaceList(label, page.items, nextPage = if (page.hasNextPage) 2 else null, now)
            }
        }
    }
}

/** The first [items] of a list, and whether it [has more][hasMore] than those. */
data class CatalogueListStart(val items: List<CatalogueItem>, val hasMore: Boolean)

private data class ListStart(val fetchedAt: Instant, val start: CatalogueListStart)

private fun List<ListStartRow>.toStarts(count: Int): Map<String, ListStart> = groupBy { it.label }
    .mapValues { (_, rows) ->
        // One more, to know whether there is one.
        val items = rows.asSequence().mapNotNull { it.toItem() }.take(count + 1).toList()
        val hasMore = items.size > count || rows.first().nextPage != null
        ListStart(rows.first().fetchedAt, CatalogueListStart(items.take(count), hasMore))
    }

private fun ListStartRow.toItem(): CatalogueItem? = when {
    media != null -> CatalogueItem.Media(media.toCard(), edge)
    person != null -> CatalogueItem.Person(person.toCard(), edge)
    else -> null
}

private val log = Logger.withTag("CatalogueListStarts")
