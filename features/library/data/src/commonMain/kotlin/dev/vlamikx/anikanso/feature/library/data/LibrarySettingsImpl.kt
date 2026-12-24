// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.domain.LibrarySelection
import dev.vlamikx.anikanso.feature.library.domain.LibrarySettings
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Keeps where the Library was left, and its sort, in the app's settings file, through [store]. */
@ContributesBinding(AppScope::class)
@Inject
internal class LibrarySettingsImpl(private val store: SettingsStore) : LibrarySettings {

    override fun selection(): Flow<LibrarySelection> = combine(
        store.value(Type),
        store.value(AnimeTab),
        store.value(MangaTab),
        store.value(Sort),
    ) { type, animeTab, mangaTab, sort ->
        val tabs = buildMap {
            animeTab?.let { put(MediaType.ANIME, it) }
            mangaTab?.let { put(MediaType.MANGA, it) }
        }
        LibrarySelection(type, tabs, sort)
    }

    override suspend fun setType(type: MediaType): Result<Unit> = store.set(Type, type)

    override suspend fun setTab(type: MediaType, tab: LibraryTab): Result<Unit> = when (type) {
        MediaType.ANIME -> store.set(AnimeTab, tab)
        MediaType.MANGA -> store.set(MangaTab, tab)
    }

    override suspend fun setSort(sort: LibrarySort): Result<Unit> = store.set(Sort, sort)
}

private val Type = Setting(
    name = "library_type",
    default = MediaType.ANIME,
    storedValues = mapOf(MediaType.ANIME to "anime", MediaType.MANGA to "manga"),
)

private val AnimeTab = tabSetting("library_anime_tab")
private val MangaTab = tabSetting("library_manga_tab")

/** A status by its name here, or a Custom list by the Viewer's name for it after [LIST_PREFIX]. */
private fun tabSetting(name: String) = Setting<LibraryTab?>(
    name = name,
    default = null,
    encode = { tab ->
        when (tab) {
            null -> ""
            is LibraryTab.Status -> StatusNames.getValue(tab.status)
            is LibraryTab.CustomList -> LIST_PREFIX + tab.name
        }
    },
    decode = { stored ->
        if (stored.startsWith(LIST_PREFIX)) {
            LibraryTab.CustomList(stored.removePrefix(LIST_PREFIX))
        } else {
            StatusNames.entries.firstOrNull { it.value == stored }?.let { LibraryTab.Status(it.key) }
        }
    },
)

private const val LIST_PREFIX = "list:"

private val StatusNames = mapOf(
    MediaListStatus.CURRENT to "watching",
    MediaListStatus.REPEATING to "rewatching",
    MediaListStatus.PLANNING to "planning",
    MediaListStatus.COMPLETED to "completed",
    MediaListStatus.PAUSED to "paused",
    MediaListStatus.DROPPED to "dropped",
)

private val SortNames = mapOf(
    LibrarySortKey.LAST_UPDATED to "last_updated",
    LibrarySortKey.TITLE to "title",
    LibrarySortKey.SCORE to "score",
    LibrarySortKey.PROGRESS to "progress",
    LibrarySortKey.LAST_ADDED to "last_added",
    LibrarySortKey.STARTED to "started",
    LibrarySortKey.COMPLETED to "completed",
)

private val Sort = Setting(
    name = "library_sort",
    default = LibrarySort(),
    storedValues = SortNames.flatMap { (key, name) ->
        listOf(LibrarySort(key) to name, LibrarySort(key, reversed = true) to "${name}_reversed")
    }.toMap(),
)
