// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.common.Sync
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.domain.LibraryPage
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
import dev.vlamikx.anikanso.feature.library.domain.LibrarySelection
import dev.vlamikx.anikanso.feature.library.domain.LibrarySettings
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

/**
 * The page of the Library that is open: the type and tab picked last, and rows that hold still until the next visit.
 * One belongs to one screen.
 */
@Inject
internal class OpenLibraryPage(
    private val repository: LibraryRepository,
    private val settings: LibrarySettings,
    private val sync: Sync,
) {
    /** The type and tabs picked here, starting from the stored ones. Null until those have been read. */
    private val selection = MutableStateFlow<LibrarySelection?>(null)

    /** How often the Library has been picked in the navigation bar or rail. */
    private val picks = MutableStateFlow(0)

    /**
     * The open type and its page, null until a Sync has fetched the Library once. It reads the rows anew when another
     * tab or type is picked, when the Library itself is, and when a Sync finishes.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val pages: Flow<Pair<MediaType, LibraryPage?>> = combine(
        selection.filterNotNull(),
        picks,
        sync.status.map { it.lastFinishedAt }.distinctUntilChanged(),
    ) { selected, _, _ -> selected }.flatMapLatest { (type, tabs) ->
        heldPage(type, tabs[type]).map { page -> type to page }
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

    /** A pick made before the stored ones have been read changes those. */
    private suspend fun select(change: LibrarySelection.() -> LibrarySelection) {
        selection.filterNotNull().first()
        selection.update { it?.change() }
    }

    /**
     * The page as it is now, whose rows then hold still: they follow their entries, and keep their places. So nothing
     * moves away from under a finger. While there is no tab, it waits for one.
     */
    private fun heldPage(type: MediaType, tab: LibraryTab?): Flow<LibraryPage?> = flow {
        val read = repository.page(type, tab)
            .onEach { page -> if (page?.selected == null) emit(page) }
            .first { page -> page?.selected != null } ?: return@flow
        emitAll(repository.page(type, read.selected, held = read.rows.map { it.media.id }))
    }
}
