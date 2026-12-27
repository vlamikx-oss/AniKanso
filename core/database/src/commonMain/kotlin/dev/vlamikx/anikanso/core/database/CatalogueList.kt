// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingConfig
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.room3.withWriteTransaction
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.mapFailure
import dev.vlamikx.anikanso.core.common.mapValue
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.PersonCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** How many items a page of most lists asks AniList for: the most it gives. */
const val CATALOGUE_PAGE_SIZE = 50

/** The same for a list inside a media, a character or a staff member, of which AniList gives no more at a time. */
const val NESTED_PAGE_SIZE = 25

/**
 * How a `Pager` over a [CatalogueList] reads the list from Room. It reads less than a page of [CATALOGUE_PAGE_SIZE] at a
 * time, because Paging asks for the next page as soon as it has read everything cached: opening a list would always fetch
 * one page more than anyone looks at. After each change Paging reads the first load again around what shows, so that has
 * to be as much as fills a wide window, or the list would jump. It is more than a page of [NESTED_PAGE_SIZE], so such a
 * list does fetch its second page when it is opened.
 */
val CataloguePaging = PagingConfig(
    pageSize = 20,
    prefetchDistance = 10,
    initialLoadSize = 40,
    enablePlaceholders = false,
)

/** AniList gives out no more of a list than this, however many pages it says there are. */
private const val ANILIST_LIST_CAP = 5_000

/**
 * One page of a list, as a `data` Layer fetched it. The [owner] is the title whose list it is, if AniList gave its card
 * too. It is stored with the page, so that a screen that opened by a link knows what it shows.
 *
 * AniList may list the same item several times, such as a title for each thing that someone did on it. With
 * [mergeEdges] the list has each item once, where it came first, on whichever page the others are. Without it, every
 * one of them is an item.
 */
data class CataloguePage(
    val items: List<CatalogueItem>,
    val hasNextPage: Boolean,
    val owner: MediaCard? = null,
    val mergeEdges: EdgeMerge? = null,
)

/** What an item keeps as its edge when the list has it already with [kept], and AniList lists it again with [repeated]. */
fun interface EdgeMerge {
    fun merge(kept: String?, repeated: String?): String?
}

/** One item of a list: its card, and JSON for what belongs to its place in this list, such as a character's role. */
sealed interface CatalogueItem {
    val edge: String?

    data class Media(val card: MediaCard, override val edge: String? = null) : CatalogueItem

    data class Person(val card: PersonCard, override val edge: String? = null) : CatalogueItem
}

/**
 * One paged list of the Catalogue: cached in Room under its [label], and fetched a page at a time (ADR-0054). A screen
 * shows all of it through a `Pager` with [CataloguePaging] and [mediator], or only its start with [firstMedia]. Both fill
 * the same rows, so a list opened from its start doesn't fetch the first page again.
 *
 * [label] is a [pagedListLabel]. A list fetched longer than [ttl] ago is fetched again when it's opened. [fetch] asks
 * for one page of [pageSize], counted from 1, and fails with an `AppError`. The list ends where AniList's does, or after
 * [maxItems].
 *
 * One that [starts stored][startsStored] has its first page from another request, a [SnapshotWithLists]. It fetches only
 * the pages after that, and [pagesOnceStored] shows it.
 */
class CatalogueList(
    private val label: String,
    private val ttl: Duration,
    private val database: AppDatabase,
    private val clock: Clock,
    private val maxItems: Int = ANILIST_LIST_CAP,
    private val pageSize: Int = CATALOGUE_PAGE_SIZE,
    private val startsStored: Boolean = false,
    private val fetch: suspend (page: Int) -> Result<CataloguePage>,
) {
    init {
        require(maxItems in pageSize..ANILIST_LIST_CAP && maxItems % pageSize == 0) {
            "A list is whole pages of $pageSize, up to $ANILIST_LIST_CAP items, not $maxItems"
        }
    }

    private val lists = database.pagedListDao()
    private val keys = database.remoteKeyDao()

    /** What starts stored is kept fresh by what stored it. */
    private val freshFor = if (startsStored) Duration.INFINITE else ttl

    /**
     * The first [count] media of the list, for a row, kept fresh as [cached] does: they show from Room at once, and page
     * 1 is fetched when it's missing, past its TTL or with [force]. A list that has no media is an empty value.
     */
    fun firstMedia(count: Int, showAdult: Boolean, force: Boolean = false): Flow<Cached<List<MediaCard>>> = cached(
        row = lists.firstMedia(label, count, showAdult).map { it.ifEmpty { null } },
        fetchedAt = { it.first().fetchedAt },
        ttl = ttl,
        clock = clock,
        force = force,
        fetch = { refresh().map {} },
    ).map { it.mapValue { rows -> rows.mapNotNull { row -> row.media?.toCard() } } }
        .onStart {
            databaseAccess {
                keys.stampUsed(label, clock.now())
            }.onFailure { log.w(it) { "Stamping a list as used failed." } }
        }

    /**
     * Fills the list for a `Pager`. Opening the list within its TTL fetches nothing. Past it, the stale list shows while
     * page 1 is fetched. A refresh that the Pager is asked for, such as a pull-to-refresh, always fetches.
     *
     * [onRefreshed] is told each time a refresh ends, with its failure if it had one, so that a screen knows when the one
     * it asked for is over. One that was cancelled has no failure. The Pager's load states can't tell that: a fast
     * refresh may never show in them.
     */
    @OptIn(ExperimentalPagingApi::class) // `RemoteMediator`. Every opt-in is allowed where an API needs it (ADR-0014).
    fun <T : Any> mediator(onRefreshed: (failure: Throwable?) -> Unit = {}): RemoteMediator<Int, T> =
        object : RemoteMediator<Int, T>() {

            override suspend fun initialize(): InitializeAction {
                val fresh = databaseAccess {
                    keys.stampUsed(label, clock.now())
                    val key = keys.remoteKey(label)
                    // One that only shows something further on has to load, and only a refresh does without items.
                    key != null && isFresh(key.fetchedAt, freshFor, clock.now()) && !hidesAllAndGoesOn()
                }.getOrDefault(false)
                return if (fresh) InitializeAction.SKIP_INITIAL_REFRESH else InitializeAction.LAUNCH_INITIAL_REFRESH
            }

            // An empty list may be appended to before the refresh that is still to come, so only a refresh fills it. This
            // also has to be quick: Paging forgets what the list with its first items asks for meanwhile.
            override suspend fun load(loadType: LoadType, state: PagingState<Int, T>): MediatorResult {
                val result = when (loadType) {
                    LoadType.REFRESH -> startAndReport(onRefreshed)
                        .fold(onSuccess = { skipHiddenPages() }, onFailure = { Result.failure(it) })

                    LoadType.APPEND -> if (state.isEmpty()) databaseAccess { endedEmpty() } else append()

                    // A list starts at its first page.
                    LoadType.PREPEND -> Result.success(true)
                }
                return result.fold(onSuccess = MediatorResult::Success, onFailure = MediatorResult::Error)
            }
        }

    /** When the first page that is stored was fetched, or null while there is none. */
    internal val storedAt: Flow<Instant?>
        get() = keys.remoteKeys(listOf(label)).map { it.firstOrNull()?.fetchedAt }.distinctUntilChanged()

    /** The [refresh] of a mediator, which says when it is over and how it ended. */
    private suspend fun startAndReport(onRefreshed: (failure: Throwable?) -> Unit): Result<Boolean> {
        // There is nothing to fetch but the pages that hidden ones hold back.
        if (startsStored) return Result.success(false)
        var failure: Throwable? = null
        try {
            return refresh().onFailure { failure = it }
        } finally {
            // One that was cancelled, as when the screen changes to another list, is over too.
            onRefreshed(failure)
        }
    }

    /** Fetches page 1 and puts it in the place of everything cached. Gives whether that is the whole list. */
    private suspend fun refresh(): Result<Boolean> = load(FIRST_PAGE) { page ->
        database.replaceList(label, page, page.pageAfter(FIRST_PAGE), clock.now())
    }

    /** Fetches the page after the last one cached and adds it. Gives whether the list has reached its end. */
    private suspend fun append(): Result<Boolean> {
        val key = databaseAccess { keys.remoteKey(label) }.getOrElse { return Result.failure(it) }
            // Deleted meanwhile, such as by a logout.
            ?: return Result.success(false)
        val number = key.nextPage ?: return Result.success(true)
        var replaced = false
        val reachedEnd = load(number) { page ->
            // Something replaced or deleted the list meanwhile, such as a refresh or a logout. The page isn't its next.
            val current = keys.remoteKey(label)?.takeIf { it.nextPage == number && it.fetchedAt == key.fetchedAt }
            replaced = current == null
            if (current != null) {
                database.addToList(label, page)
                keys.upsert(current.copy(nextPage = page.pageAfter(number)))
            }
        }
        // Paging asks once for each end it reaches, so the new list gets its own next page now or never.
        return if (replaced) append() else reachedEnd
    }

    /** Fetches page [number] and runs [store] on it in one transaction. Gives whether the list has reached its end. */
    private suspend fun load(number: Int, store: suspend (CataloguePage) -> Unit): Result<Boolean> = fetch(number)
        // A page that can't be stored is a failed load too: a list only shows what is in the database.
        .fold(
            onSuccess = { page ->
                databaseAccess {
                    database.withWriteTransaction {
                        page.owner?.let { database.catalogueDao().upsert(media = listOf(it)) }
                        store(page)
                        reachedEnd()
                    }
                }
            },
            onFailure = { Result.failure(it) },
        )
        .onFailure { log.w(it) { "Loading page $number of a list failed." } }

    /** Whether what is cached is the whole list. A list that was never fetched, or was deleted, isn't. */
    private suspend fun reachedEnd(): Boolean = keys.remoteKey(label)?.let { it.nextPage == null } ?: false

    /**
     * Fetches on while everything cached is hidden, such as a first page of only adult media. Paging would not ask for
     * more: it does so when someone nears the last item, and there is none. Gives [endedEmpty].
     */
    private suspend fun skipHiddenPages(): Result<Boolean> {
        while (databaseAccess { hidesAllAndGoesOn() }.getOrElse { return Result.failure(it) }) {
            append().onFailure { return Result.failure(it) }
        }
        return databaseAccess { endedEmpty() }
    }

    private suspend fun hidesAllAndGoesOn(): Boolean {
        val next = keys.remoteKey(label)?.nextPage ?: return false
        return next <= LAST_HIDDEN_PAGE && !database.showsAnything(label)
    }

    /**
     * Whether the list has nothing to show, and nothing more is fetched for it. The screen hears of the end at once,
     * but of new items only when Room has read them. So while it still shows none, an end without this would tell it
     * that there are none. With its items on screen, the list is asked for its next page, and says then that it has ended.
     */
    private suspend fun endedEmpty(): Boolean {
        val key = keys.remoteKey(label) ?: return false
        val goesOn = key.nextPage != null && key.nextPage <= LAST_HIDDEN_PAGE
        return !goesOn && !database.showsAnything(label)
    }

    /** The page after page [number], which this is, or null when the list ends with it. */
    private fun CataloguePage.pageAfter(number: Int): Int? =
        (number + 1).takeIf { hasNextPage && number * pageSize < maxItems }
}

private const val FIRST_PAGE = 1

/**
 * How far a list is fetched whose pages have all been hidden so far. AniList answers 30 requests a minute, which one
 * list must not use up.
 */
private const val LAST_HIDDEN_PAGE = 4

/**
 * Whether the list called [label] has an item, or is worth opening to look for one: its first page may have nothing to
 * show while a later one does. Adult media count too.
 */
fun AppDatabase.mayHaveItems(label: String): Flow<Boolean> =
    remoteKeyDao().hasItemsOrGoesOn(label, LAST_HIDDEN_PAGE).distinctUntilChanged()

/** Whether the list called [label] has an item that isn't hidden from the Viewer. */
private suspend fun AppDatabase.showsAnything(label: String): Boolean =
    pagedListDao().showsAnything(label, viewerDao().optionValues().first().displayAdultContent)

/** Puts [page], a list's first one, in the place of everything cached of it. Call it in a transaction. */
internal suspend fun AppDatabase.replaceList(label: String, page: CataloguePage, nextPage: Int?, now: Instant) {
    pagedListDao().delete(label)
    addToList(label, page)
    remoteKeyDao().upsert(RemoteKeyEntity(label, nextPage, fetchedAt = now, lastUsedAt = now))
}

/** Adds [page] after what is cached of the list, or into it where the page merges what it repeats. */
private suspend fun AppDatabase.addToList(label: String, page: CataloguePage) {
    catalogueDao().upsert(
        media = page.items.filterIsInstance<CatalogueItem.Media>().map { it.card },
        people = page.items.filterIsInstance<CatalogueItem.Person>().map { it.card },
    )
    val lists = pagedListDao()
    if (page.items.isEmpty()) {
        // Paging goes on past a page with nothing in it once it hears of a change, so the last item is written again.
        lists.lastItem(label)?.let { lists.update(listOf(it)) }
        return
    }
    val start = lists.nextPosition(label)
    val merge = page.mergeEdges
    if (merge == null) {
        lists.insert(page.items.mapIndexed { index, item -> item.at(label, start + index) })
        return
    }
    val cached = lists.itemsWithIds(label, page.items.map { it.id }.distinct())
    val merged = cached.associateByTo(LinkedHashMap()) { it.kind to it.id }
    var next = start
    for (item in page.items.map { it.at(label, position = start) }) {
        val place = item.kind to item.id
        val kept = merged[place]
        merged[place] = kept?.copy(edge = merge.merge(kept.edge, item.edge)) ?: item.copy(position = next++)
    }
    val (added, changed) = (merged.values - cached.toSet()).partition { it.position >= start }
    lists.insert(added)
    lists.update(changed)
}

private val CatalogueItem.id: Int
    get() = when (this) {
        is CatalogueItem.Media -> card.id
        is CatalogueItem.Person -> card.id
    }

private fun CatalogueItem.at(label: String, position: Int) = when (this) {
    is CatalogueItem.Media -> PagedListItemEntity(label, position, PagedItemKind.MEDIA, card.id, edge)
    is CatalogueItem.Person -> PagedListItemEntity(label, position, card.kind.asPagedItem, card.id, edge)
}

/** Runs [block] on the database. Its failure becomes an [AppError], as every repository promises. */
internal suspend fun <T> databaseAccess(block: suspend () -> T): Result<T> =
    runSuspendCatching { block() }.mapFailure { AppError.Unknown(it) }

private val log = Logger.withTag("CatalogueList")
