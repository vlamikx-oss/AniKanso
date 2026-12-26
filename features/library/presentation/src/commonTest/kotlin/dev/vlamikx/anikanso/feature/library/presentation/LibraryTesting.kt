// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.library.domain.LibraryPage
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
import dev.vlamikx.anikanso.feature.library.domain.LibraryRow
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.vlamikx.anikanso.feature.library.domain.LibrarySelection
import dev.vlamikx.anikanso.feature.library.domain.LibrarySettings
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.library.domain.TabCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Has the [rows] of each type, or null before the first full fetch. It has a tab for each status among them. */
internal class FakeLibraryRepository : LibraryRepository {

    val rows = MutableStateFlow<List<LibraryRow>?>(null)

    override val titleLanguage = MutableStateFlow(TitleLanguage.ENGLISH)

    override fun page(type: MediaType, tab: LibraryTab?, sort: LibrarySort, held: List<Int>?): Flow<LibraryPage?> =
        rows.map { all ->
            all?.filter { it.media.type == type }?.let { ofType ->
                val tabs = (ofType.groupingBy { it.status }.eachCount() + heldTab(ofType, tab, held))
                    .map { (status, count) -> TabCount(LibraryTab.Status(status), count) }
                val selected = (tabs.firstOrNull { it.tab == tab } ?: tabs.firstOrNull())?.tab
                LibraryPage(
                    tabs = tabs,
                    selected = selected,
                    rows = held?.mapNotNull { id -> ofType.firstOrNull { it.media.id == id } }
                        ?: ofType.filter { LibraryTab.Status(it.status) == selected }.sortedFor(sort),
                    titleLanguage = TitleLanguage.ENGLISH,
                    scoreFormat = ScoreFormat.POINT_5,
                )
            }
        }

    /** Looks for the whole query in the romaji title, and at the statuses and the genres of the filters only. */
    override fun search(
        type: MediaType,
        search: LibrarySearch,
        sort: LibrarySort,
        held: List<Int>?,
    ): Flow<LibraryPage?> = rows.map { all ->
        all?.filter { it.media.type == type }?.let { ofType ->
            LibraryPage(
                tabs = emptyList(),
                selected = null,
                rows = held?.mapNotNull { id -> ofType.firstOrNull { it.media.id == id } }
                    ?: ofType.filter { it.matches(search) }.sortedFor(sort),
                titleLanguage = TitleLanguage.ENGLISH,
                scoreFormat = ScoreFormat.POINT_5,
            )
        }
    }

    override fun genres(type: MediaType): Flow<List<String>> = rows.map { all ->
        all.orEmpty().filter { it.media.type == type }.flatMap { it.media.genres }.distinct().sorted()
    }

    private fun LibraryRow.matches(search: LibrarySearch): Boolean {
        val (query, filters) = search
        return query in media.title.romaji.orEmpty() &&
            (filters.statuses.isEmpty() || status in filters.statuses) && media.genres.containsAll(filters.genres)
    }

    /** Sorted by score only, the highest first, and otherwise as they are. Reversing works for each. */
    private fun List<LibraryRow>.sortedFor(sort: LibrarySort): List<LibraryRow> {
        val sorted = if (sort.by == LibrarySortKey.SCORE) sortedByDescending { it.scoreRaw } else this
        return if (sort.reversed) sorted.reversed() else sorted
    }

    /** The open tab with no entry left, which stays while its rows are held. */
    private fun heldTab(ofType: List<LibraryRow>, tab: LibraryTab?, held: List<Int>?): Map<MediaListStatus, Int> {
        val status = (tab as? LibraryTab.Status)?.status ?: return emptyMap()
        return if (held == null || ofType.any { it.status == status }) emptyMap() else mapOf(status to 0)
    }
}

/** Keeps the Library's Settings in memory. */
internal class FakeLibrarySettings(stored: LibrarySelection = LibrarySelection()) : LibrarySettings {

    val selection = MutableStateFlow(stored)

    override fun selection(): Flow<LibrarySelection> = selection

    override suspend fun setType(type: MediaType): Result<Unit> {
        selection.value = selection.value.copy(type = type)
        return Result.success(Unit)
    }

    override suspend fun setTab(type: MediaType, tab: LibraryTab): Result<Unit> {
        selection.value = selection.value.copy(tabs = selection.value.tabs + (type to tab))
        return Result.success(Unit)
    }

    override suspend fun setSort(sort: LibrarySort): Result<Unit> {
        selection.value = selection.value.copy(sort = sort)
        return Result.success(Unit)
    }
}

internal fun libraryRow(id: Int, status: MediaListStatus, type: MediaType = MediaType.ANIME) = LibraryRow(
    media = MediaCard(
        id = id,
        type = type,
        format = MediaFormat.TV,
        status = null,
        isAdult = false,
        title = MediaTitle(romaji = "Title $id", english = null, native = null),
        cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
        episodes = 12,
        chapters = null,
        volumes = null,
        startYear = null,
        weightedScore = null,
        genres = emptyList(),
        nextAiringEpisode = null,
    ),
    status = status,
    progress = 3,
    scoreRaw = 60,
    airedEpisodes = 5,
)
