// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.common.Sync
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.domain.LibraryPage
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.vlamikx.anikanso.feature.library.domain.LibrarySelection
import dev.vlamikx.anikanso.feature.library.domain.LibrarySettings
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.updateAndGet

/**
 * The page of the Library that is open: the type, tab and sort picked last, and rows that hold still until the next
 * visit. One belongs to one screen.
 */
@Inject
internal class OpenLibraryPage(
    private val repository: LibraryRepository,
    private val settings: LibrarySettings,
    sync: Sync,
    private val removal: EntryRemoval,
    private val search: OpenLibrarySearch,
) {
    /** The type, tabs and sort picked here, starting from the stored ones. Null until those have been read. */
    private val selection = MutableStateFlow<LibrarySelection?>(null)

    /** How often the Library has been picked in the navigation bar or rail. */
    private val picks = MutableStateFlow(0)

    /**
     * What is open: a tab, or what the search finds. It reads the rows anew when another tab, type or sort is picked, or
     * something else is searched for, when the Library itself is picked, and when a Sync finishes.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val pages: Flow<OpenPage> = combine(
        selection.filterNotNull(),
        search.searches,
        picks,
        sync.status.map { it.lastFinishedAt }.distinctUntilChanged(),
    ) { selected, searched, _, _ -> selected to searched }.flatMapLatest { (selected, searched) ->
        val (type, tabs, sort) = selected
        val page = if (searched == null) heldPage(type, tabs[type], sort) else heldFinds(type, searched, sort)
        page.map { OpenPage(type, sort, it, searched) }
    }

    /** What the open search shows, or null while it is closed. */
    val searchStates: Flow<LibrarySearchState?> = search.states(selection.filterNotNull().map { it.type })

    /** Opens what was picked last, in this run of the app or an earlier one. */
    suspend fun restore() {
        selection.value = settings.selection().first()
    }

    /** The Library came on screen, picked [times] times so far. */
    fun shown(times: Int) {
        picks.value = times
    }

    fun onSearchEvent(event: LibrarySearchEvent) = search.onEvent(event)

    /** Opens the [type], and gives whether that could be kept for the next run. */
    suspend fun pick(type: MediaType): Result<Unit> {
        select { copy(type = type) }
        return settings.setType(type)
    }

    /**
     * Opens the [tab] of the [type], and gives whether that could be kept for the next run. When it is the one
     * [shown] by default, that is no new visit to it.
     */
    suspend fun pick(type: MediaType, tab: LibraryTab, shown: LibraryTab?): Result<Unit> {
        select { if (tabs[type] == null && tab == shown) this else copy(tabs = tabs + (type to tab)) }
        return settings.setTab(type, tab)
    }

    /** Sorts every tab by [key], or reverses that sort, and gives whether it could be kept for the next run. */
    suspend fun pick(key: LibrarySortKey): Result<Unit> {
        val picked = select { copy(sort = sort.picked(key)) }
        return settings.setSort(picked.sort)
    }

    /** A pick made before the stored ones have been read changes those. */
    private suspend fun select(change: LibrarySelection.() -> LibrarySelection): LibrarySelection {
        selection.filterNotNull().first()
        return checkNotNull(selection.updateAndGet { it?.change() })
    }

    /** The page as it is now, whose rows then hold still. While there is no tab, it waits for one. */
    private fun heldPage(type: MediaType, tab: LibraryTab?, sort: LibrarySort): Flow<LibraryPage?> = holdStill(
        pages = repository.page(type, tab, sort),
        isReady = { it.selected != null },
        held = { page, mediaIds -> repository.page(type, page.selected, sort, held = mediaIds) },
    )

    /** What [searched] finds now, whose rows then hold still too. */
    private fun heldFinds(type: MediaType, searched: LibrarySearch, sort: LibrarySort): Flow<LibraryPage?> = holdStill(
        pages = repository.search(type, searched, sort),
        held = { _, mediaIds -> repository.search(type, searched, sort, held = mediaIds) },
    )

    /**
     * The first of the [pages] that [isReady], and then the same rows as [held] gives them: they follow their entries, and
     * keep their places, unless one was hidden or taken out of the open Custom list. So nothing else moves away from
     * under a finger.
     *
     * An entry whose removal was undone after the rows were read isn't among them, so they are read anew then.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`.
    private fun holdStill(
        pages: Flow<LibraryPage?>,
        isReady: (LibraryPage) -> Boolean = { true },
        held: (page: LibraryPage, mediaIds: List<Int>) -> Flow<LibraryPage?>,
    ): Flow<LibraryPage?> = flow {
        var mediaIds = emptyList<Int>()
        val reads = removal.undone.filter { it == null || mediaIds.isEmpty() || it.mediaId !in mediaIds }
        emitAll(
            reads.transformLatest {
                val read = pages.onEach { page -> if (page == null || !isReady(page)) emit(page) }
                    .filterNotNull()
                    .first(isReady)
                mediaIds = read.rows.map { row -> row.media.id }
                emitAll(held(read, mediaIds))
            },
        )
    }
}

/**
 * The open [type] in its [sort], and its [page], null until a Sync has fetched the Library once. With [searched], the page
 * is what that finds.
 */
internal data class OpenPage(
    val type: MediaType,
    val sort: LibrarySort,
    val page: LibraryPage?,
    val searched: LibrarySearch? = null,
)
