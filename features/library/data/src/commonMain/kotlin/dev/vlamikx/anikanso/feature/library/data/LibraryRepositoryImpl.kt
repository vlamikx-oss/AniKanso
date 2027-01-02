// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryWithMedia
import dev.vlamikx.anikanso.core.database.StoredAiring
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.storedAiring
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.StatusOrder
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.feature.library.domain.LibraryPage
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
import dev.vlamikx.anikanso.feature.library.domain.LibraryRow
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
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
import kotlinx.serialization.json.Json
import kotlin.time.Clock

/** Reads the Library from the tables that its Sync fills. */
@ContributesBinding(AppScope::class)
@Inject
internal class LibraryRepositoryImpl(
    private val database: AppDatabase,
    private val dispatchers: DispatcherProvider,
    clock: Clock,
) : LibraryRepository {

    private val library = database.libraryDao()

    private val airing = database.airingScheduleDao().storedAiring(clock)

    override val titleLanguage: Flow<TitleLanguage> =
        database.viewerDao().optionValues().map { it.titleLanguage }.distinctUntilChanged()

    override fun page(type: MediaType, tab: LibraryTab?, sort: LibrarySort, held: List<Int>?): Flow<LibraryPage?> =
        onceFetched { options -> storedPage(type, tab, sort, held, options) }

    override fun search(
        type: MediaType,
        search: LibrarySearch,
        sort: LibrarySort,
        held: List<Int>?,
    ): Flow<LibraryPage?> = onceFetched { options ->
        val showAdult = options.displayAdultContent
        val entries = if (held != null) {
            library.entriesWithStatusOrOf(emptySet(), held.toSet(), showAdult).map { it.inOrderOf(held) }
        } else {
            found(type, search, showAdult).map { it.sortedFor(sort, options.titleLanguage) }
        }
        entries.combine(airing) { rows, airing -> rows.toPage(tabs = emptyList(), selected = null, options, airing) }
    }

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun genres(type: MediaType): Flow<List<String>> =
        database.viewerDao().optionValues().map { it.displayAdultContent }.distinctUntilChanged()
            .flatMapLatest { showAdult -> library.genres(type, showAdult) }
            .distinctUntilChanged()

    private fun found(type: MediaType, search: LibrarySearch, showAdult: Boolean): Flow<List<LibraryEntryWithMedia>> {
        val filters = search.filters
        return library.search(
            type = type,
            patterns = searchPatterns(search.query),
            genres = Json.encodeToString(filters.genres),
            excludedGenres = filters.excludedGenres,
            showAdult = showAdult,
        ).map { entries -> entries.filter { it.passes(filters) } }
    }

    /** It [read]s the entries only once there was a full fetch, so an empty page always means an empty Library. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun onceFetched(read: (ViewerOptionValues) -> Flow<LibraryPage>): Flow<LibraryPage?> =
        library.sync().map { it != null }.distinctUntilChanged().flatMapLatest { fetchedOnce ->
            if (fetchedOnce) database.viewerDao().optionValues().flatMapLatest(read) else flowOf(null)
        }.distinctUntilChanged().flowOn(dispatchers.default)

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun storedPage(
        type: MediaType,
        tab: LibraryTab?,
        sort: LibrarySort,
        held: List<Int>?,
        options: ViewerOptionValues,
    ): Flow<LibraryPage> {
        val showAdult = options.displayAdultContent
        return tabs(type, showAdult, heldTab = tab.takeIf { held != null }).flatMapLatest { tabs ->
            val selected = (tabs.firstOrNull { it.tab == tab } ?: tabs.firstOrNull())?.tab
            val entries = if (held != null && selected != null && selected == tab) {
                heldEntries(type, selected, held, showAdult)
            } else {
                entries(type, selected, showAdult).map { it.sortedFor(sort, options.titleLanguage) }
            }
            entries.combine(airing) { rows, airing -> rows.toPage(tabs, selected, options, airing) }
        }
    }

    /**
     * Those of the [held] media that still show in the [tab]. A changed status is no reason to go, as the row says it.
     * Nothing on the row says that it is hidden now, or in the Custom list no more.
     */
    private fun heldEntries(
        type: MediaType,
        tab: LibraryTab,
        held: List<Int>,
        showAdult: Boolean,
    ): Flow<List<LibraryEntryWithMedia>> = when (tab) {
        is LibraryTab.Status -> library.entriesWithStatusOrOf(emptySet(), held.toSet(), showAdult)
            .map { entries -> entries.filterNot { it.entry.hiddenFromStatusLists } }

        is LibraryTab.CustomList -> library.entriesInCustomList(type, tab.name, showAdult)
    }.map { it.inOrderOf(held) }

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
    private fun customLists(type: MediaType): Flow<List<String>> =
        database.viewerDao().viewer().map { it?.customLists(type).orEmpty() }.distinctUntilChanged()

    private fun entries(type: MediaType, tab: LibraryTab?, showAdult: Boolean): Flow<List<LibraryEntryWithMedia>> =
        when (tab) {
            null -> flowOf(emptyList())
            is LibraryTab.Status -> library.entriesWithStatus(type, tab.status, showAdult)
            is LibraryTab.CustomList -> library.entriesInCustomList(type, tab.name, showAdult)
        }
}

/** The entries of these media, in the same order. */
private fun List<LibraryEntryWithMedia>.inOrderOf(mediaIds: List<Int>): List<LibraryEntryWithMedia> {
    val byMedia = associateBy { it.entry.mediaId }
    return mediaIds.mapNotNull { byMedia[it] }
}

private fun LibraryEntryWithMedia.toRow(airing: StoredAiring): LibraryRow {
    val card = airing.withNextEpisode(media.toCard())
    return LibraryRow(
        media = card,
        status = entry.status,
        progress = entry.progress,
        scoreRaw = entry.scoreRaw,
        airedEpisodes = airing.airedEpisodes(card),
    )
}

private fun List<LibraryEntryWithMedia>.toPage(
    tabs: List<TabCount>,
    selected: LibraryTab?,
    options: ViewerOptionValues,
    airing: StoredAiring,
) = LibraryPage(
    tabs = tabs,
    selected = selected,
    rows = map { it.toRow(airing) },
    titleLanguage = options.titleLanguage,
    scoreFormat = options.scoreFormat,
)
