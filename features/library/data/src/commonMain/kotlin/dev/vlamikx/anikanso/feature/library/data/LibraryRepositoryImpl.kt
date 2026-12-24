// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryWithMedia
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.core.model.airedEpisodes
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.feature.library.domain.LibraryPage
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
import dev.vlamikx.anikanso.feature.library.domain.LibraryRow
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.library.domain.TabCount
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

/** Reads the Library from the tables that its Sync fills. */
@ContributesBinding(AppScope::class)
@Inject
internal class LibraryRepositoryImpl(private val database: AppDatabase, private val dispatchers: DispatcherProvider) :
    LibraryRepository {

    private val library = database.libraryDao()

    override val titleLanguage: Flow<TitleLanguage> =
        database.viewerDao().optionValues().map { it.titleLanguage }.distinctUntilChanged()

    /** It reads the entries only once there was a full fetch, so an empty page always means an empty Library. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun page(type: MediaType, tab: LibraryTab?, held: List<Int>?): Flow<LibraryPage?> =
        library.sync().map { it != null }.distinctUntilChanged().flatMapLatest { fetchedOnce ->
            if (fetchedOnce) {
                database.viewerDao().optionValues().flatMapLatest { options ->
                    storedPage(type, tab, held, options)
                }
            } else {
                flowOf(null)
            }
        }.distinctUntilChanged().flowOn(dispatchers.default)

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun storedPage(
        type: MediaType,
        tab: LibraryTab?,
        held: List<Int>?,
        options: ViewerOptionValues,
    ): Flow<LibraryPage> {
        val showAdult = options.displayAdultContent
        return tabs(type, showAdult, heldTab = tab.takeIf { held != null }).flatMapLatest { tabs ->
            val selected = (tabs.firstOrNull { it.tab == tab } ?: tabs.firstOrNull())?.tab
            val entries = if (held != null && selected == tab) {
                library.entriesOf(held, showAdult).map { it.inOrderOf(held) }
            } else {
                entries(type, selected, showAdult).map { it.lastUpdatedFirst(options.titleLanguage) }
            }
            entries.map { inOrder ->
                LibraryPage(
                    tabs = tabs,
                    selected = selected,
                    rows = inOrder.map { it.toRow() },
                    titleLanguage = options.titleLanguage,
                    scoreFormat = options.scoreFormat,
                )
            }
        }
    }

    /** Without the empty tabs, except the first and the [heldTab], whose rows still show. */
    private fun tabs(type: MediaType, showAdult: Boolean, heldTab: LibraryTab?): Flow<List<TabCount>> = combine(
        library.statusCounts(type, showAdult),
        library.customListCounts(type, showAdult),
        customLists(type),
    ) { statusCounts, listCounts, listNames ->
        val byStatus = statusCounts.associate { it.status to it.count }
        val byList = listCounts.associate { it.listName to it.count }
        val tabs = StatusOrder.map { TabCount(LibraryTab.Status(it), byStatus[it] ?: 0) } +
            listNames.map { TabCount(LibraryTab.CustomList(it), byList[it] ?: 0) }
        if (tabs.all { it.count == 0 }) {
            emptyList()
        } else {
            tabs.take(1) +
                tabs.drop(1).filter { it.count > 0 || it.tab == heldTab }
        }
    }.distinctUntilChanged()

    /** The names of the Viewer's Custom lists of the [type], in their order. */
    private fun customLists(type: MediaType): Flow<List<String>> = database.viewerDao().viewer().map { viewer ->
        when (type) {
            MediaType.ANIME -> viewer?.animeCustomLists
            MediaType.MANGA -> viewer?.mangaCustomLists
        }.orEmpty()
    }.distinctUntilChanged()

    private fun entries(type: MediaType, tab: LibraryTab?, showAdult: Boolean): Flow<List<LibraryEntryWithMedia>> =
        when (tab) {
            null -> flowOf(emptyList())
            is LibraryTab.Status -> library.entriesWithStatus(type, tab.status, showAdult)
            is LibraryTab.CustomList -> library.entriesInCustomList(type, tab.name, showAdult)
        }
}

/** The order of the status tabs, whatever order the Viewer gave the lists on AniList. */
private val StatusOrder = listOf(
    MediaListStatus.CURRENT,
    MediaListStatus.REPEATING,
    MediaListStatus.PLANNING,
    MediaListStatus.COMPLETED,
    MediaListStatus.PAUSED,
    MediaListStatus.DROPPED,
)

/** The entries of these media, in the same order. */
private fun List<LibraryEntryWithMedia>.inOrderOf(mediaIds: List<Int>): List<LibraryEntryWithMedia> {
    val byMedia = associateBy { it.entry.mediaId }
    return mediaIds.mapNotNull { byMedia[it] }
}

/**
 * When this entry last changed, on AniList or here in a Pending edit, or null when AniList doesn't know. An edit counts
 * by the device's clock.
 */
private val LibraryEntryWithMedia.lastChangedAt: Instant?
    get() = (editedAt + listOfNotNull(entry.updatedAt)).maxOrNull()

/** Entries whose time nobody knows come last, and the ones changed at the same time go by title. */
private fun List<LibraryEntryWithMedia>.lastUpdatedFirst(language: TitleLanguage): List<LibraryEntryWithMedia> {
    val titles = associate { it.entry.mediaId to fold(it.media.toCard().title.shownIn(language)) }
    return sortedWith(
        compareByDescending<LibraryEntryWithMedia> { it.lastChangedAt }
            .thenBy { titles.getValue(it.entry.mediaId) }
            .thenBy { it.entry.mediaId },
    )
}

private fun LibraryEntryWithMedia.toRow(): LibraryRow {
    val card = media.toCard()
    return LibraryRow(
        media = card,
        status = entry.status,
        progress = entry.progress,
        scoreRaw = entry.scoreRaw,
        // The device stores no aired episodes yet, so the card's next one tells.
        airedEpisodes = card.airedEpisodes(newestAired = null),
    )
}
