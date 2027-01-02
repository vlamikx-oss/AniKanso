// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.withWriteTransaction
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.mapValue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * The starts of several paged lists and the [section] that one request brings, as for Media details. Each start is the
 * first page of the [CatalogueList] with its label, so that one opens without fetching it again.
 *
 * [labels] are [pagedListLabel]s. All of it is fetched again when a list or the section is missing, or was fetched longer
 * than [ttl] ago.
 */
class CatalogueListStarts<S : Any>(
    private val labels: List<String>,
    private val section: StoredMediaSection<S>,
    private val ttl: Duration,
    private val database: AppDatabase,
    private val clock: Clock,
) {
    private val lists = database.pagedListDao()
    private val keys = database.remoteKeyDao()

    /**
     * The first [count] items of each list by its label, and the section, kept fresh with [fetch] as [cached] does. A
     * list that isn't stored is left out, and one with nothing in it is empty. While anything is left out, the reason why
     * it couldn't be fetched stays. [fetch] gives page 1 of every list and the section, or fails with an `AppError`.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    fun items(
        count: Int,
        showAdult: Boolean,
        force: Boolean = false,
        fetch: suspend () -> Result<FetchedStarts<S>>,
    ): Flow<Cached<CatalogueStarts<S>>> = cached(
        // One more, to know whether there is one.
        row = lists.starts(labels, count + 1, showAdult).flatMapLatest { rows ->
            // Asked after each reading of the lists: readings at once may show the lists before their section.
            section.value.map { section ->
                // A login clears the lists and not the section. Nothing left makes `cached` fetch all of it again.
                StoredStarts(rows.toStarts(count), section).takeUnless { it.lists.isEmpty() }
            }
        }.distinctUntilChanged(),
        // Anything that is missing makes all of it due.
        fetchedAt = { stored ->
            val all = labels.map { stored.lists[it]?.fetchedAt } + stored.section?.fetchedAt
            all.minOf { it ?: Instant.DISTANT_PAST }
        },
        ttl = ttl,
        clock = clock,
        force = force,
        fetch = { fetch().fold(onSuccess = { store(it) }, onFailure = { Result.failure(it) }) },
    ).keepFailureWhile { it.lists.size < labels.size || it.section == null }
        .map { stored -> stored.mapValue { it.toStarts() } }
        .onStart {
            databaseAccess {
                labels.forEach { keys.stampUsed(it, clock.now()) }
            }.onFailure { log.w(it) { "Stamping lists as used failed." } }
        }

    private suspend fun store(fetched: FetchedStarts<S>): Result<Unit> = databaseAccess {
        val now = clock.now()
        database.withWriteTransaction {
            fetched.lists.forEach { (label, page) ->
                database.replaceList(label, page, nextPage = if (page.hasNextPage) 2 else null, now)
            }
            section.store(fetched.section, now)
        }
    }
}

/** What one request brought: the first page of each list by its label, and the [section]. */
data class FetchedStarts<out S>(val lists: Map<String, CataloguePage>, val section: S)

/** The stored starts by their labels, and the [section], or null when there is none. */
data class CatalogueStarts<out S>(val lists: Map<String, CatalogueListStart>, val section: S?)

/** The first [items] of a list, and whether it [has more][hasMore] than those. */
data class CatalogueListStart(val items: List<CatalogueItem>, val hasMore: Boolean)

private data class StoredStarts<out S>(val lists: Map<String, ListStart>, val section: StoredSnapshot<S>?) {
    fun toStarts() = CatalogueStarts(lists.mapValues { it.value.start }, section?.value)
}

private data class ListStart(val fetchedAt: Instant, val start: CatalogueListStart)

private fun List<ListStartRow>.toStarts(count: Int): Map<String, ListStart> = groupBy { it.label }
    .mapValues { (_, rows) ->
        val items = rows.mapNotNull { it.toItem() }
        val hasMore = items.size > count || rows.first().nextPage != null
        ListStart(rows.first().fetchedAt, CatalogueListStart(items.take(count), hasMore))
    }

private fun ListStartRow.toItem(): CatalogueItem? = when {
    media != null -> CatalogueItem.Media(media.toCard(), edge)
    person != null -> CatalogueItem.Person(person.toCard(), edge)
    else -> null
}

private val log = Logger.withTag("CatalogueListStarts")
