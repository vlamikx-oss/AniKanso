// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.common.Sync
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.domain.LibraryPage
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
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
) {
    /** The type, tabs and sort picked here, starting from the stored ones. Null until those have been read. */
    private val selection = MutableStateFlow<LibrarySelection?>(null)

    /** How often the Library has been picked in the navigation bar or rail. */
    private val picks = MutableStateFlow(0)

    /**
     * What is open. It reads the rows anew when another tab, type or sort is picked, when the Library itself is, and
     * when a Sync finishes.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val pages: Flow<OpenPage> = combine(
        selection.filterNotNull(),
        picks,
        sync.status.map { it.lastFinishedAt }.distinctUntilChanged(),
    ) { selected, _, _ -> selected }.flatMapLatest { (type, tabs, sort) ->
        heldPage(type, tabs[type], sort).map { page -> OpenPage(type, sort, page) }
    }

    /** Opens what was picked last, in this run of the app or an earlier one. */
    suspend fun restore() {
        selection.value = settings.selection().first()
    }

    /** The Library came on screen, picked [times] times so far. */
    fun shown(times: Int) {
        picks.value = times
    }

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

    /**
     * The page as it is now, whose rows then hold still: they follow their entries, and keep their places. So nothing
     * moves away from under a finger. While there is no tab, it waits for one.
     *
     * An entry whose removal was undone after the rows were read isn't among them, so they are read anew then.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`.
    private fun heldPage(type: MediaType, tab: LibraryTab?, sort: LibrarySort): Flow<LibraryPage?> = flow {
        var held = emptyList<Int>()
        val reads = removal.undone.filter { it == null || held.isEmpty() || it.mediaId !in held }
        emitAll(
            reads.transformLatest {
                val read = repository.page(type, tab, sort)
                    .onEach { page -> if (page?.selected == null) emit(page) }
                    .first { page -> page?.selected != null } ?: return@transformLatest
                held = read.rows.map { row -> row.media.id }
                emitAll(repository.page(type, read.selected, sort, held))
            },
        )
    }
}

/** The open [type] in its [sort], and its [page], null until a Sync has fetched the Library once. */
internal data class OpenPage(val type: MediaType, val sort: LibrarySort, val page: LibraryPage?)
