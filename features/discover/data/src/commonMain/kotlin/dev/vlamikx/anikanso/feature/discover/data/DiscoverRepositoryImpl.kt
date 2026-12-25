// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.Pager
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.map
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.common.mapValue
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.CatalogueList
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.database.CataloguePaging
import dev.vlamikx.anikanso.core.database.CatalogueSnapshot
import dev.vlamikx.anikanso.core.database.PagedMedia
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.pagedListLabel
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.GenresAndTags
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.domain.LibraryStatuses
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.discover.domain.RowTitles
import dev.vlamikx.anikanso.feature.discover.domain.SearchRequest
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart
import dev.vlamikx.anikanso.feature.discover.domain.currentSeason
import dev.vlamikx.anikanso.feature.discover.domain.season
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Clock

/**
 * The Charts, the Seasons and the searches as paged lists in the database, one label each, which [remote] fills. A row
 * and the Chart it is the start of are the same list, so neither fetches the first page again after the other. The shown
 * type is a Setting of Discover's own, in [settings] (ADR-0057).
 */
@ContributesBinding(AppScope::class)
@Inject
internal class DiscoverRepositoryImpl(
    private val remote: DiscoverRemoteDataSource,
    private val database: AppDatabase,
    private val settings: SettingsStore,
    private val clock: Clock,
    private val timeZone: TimeZoneProvider,
    dispatchers: DispatcherProvider,
) : DiscoverRepository {

    private val options = database.viewerDao().optionValues()

    /** Media with and without adult ones are two lists. The title language only changes how a list shows. */
    override val showAdult: Flow<Boolean> = options.map { it.displayAdultContent }.distinctUntilChanged()

    override val titleLanguage: Flow<TitleLanguage> = options.map { it.titleLanguage }.distinctUntilChanged()

    override val staffNameLanguage: Flow<StaffNameLanguage> =
        options.map { it.staffNameLanguage }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override val libraryStatuses: Flow<LibraryStatuses> = database.libraryDao().run {
        // The statuses are read after that is known, so they never miss some that the first fetch stored.
        sync().map { it != null }.distinctUntilChanged().flatMapLatest { isFetched ->
            statuses().map { entries -> LibraryStatuses(entries.associate { it.mediaId to it.status }, isFetched) }
        }
    }.distinctUntilChanged()

    override val shownType: Flow<MediaType> = settings.value(ShownType)

    override suspend fun setShownType(type: MediaType): Result<Unit> = settings.set(ShownType, type)

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun row(row: LandingRow, refresh: Boolean): Flow<Cached<RowTitles>> {
        val media = showAdult.flatMapLatest { showAdult ->
            row.list(showAdult).firstMedia(ROW_LENGTH, showAdult, force = refresh)
                .map { titles -> showAdult to titles }
        }
        return combine(media, titleLanguage) { (withAdult, titles), titleLanguage ->
            titles.mapValue { RowTitles(it, titleLanguage, withAdult) }
        }
    }

    override fun chart(chart: Chart, onRefreshed: (failure: Throwable?) -> Unit): Flow<PagingData<RankedTitle>> =
        pagesByAdult { showAdult ->
            chartList(chart, showAdult).pages(onRefreshed) {
                database.pagedListDao().media(chart.label(showAdult), showAdult)
            }
        }.map(::ranked)

    /** Another title language is another order from A to Z, and so another list. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun season(
        chart: SeasonalChart,
        onRefreshed: (failure: Throwable?) -> Unit,
    ): Flow<PagingData<RankedTitle>> = pagesByAdult { showAdult ->
        titleLanguage.map { chart.list(it) }.distinctUntilChanged().flatMapLatest { list ->
            seasonList(list, showAdult).pages(onRefreshed) {
                database.pagedListDao().media(list.label(showAdult), showAdult)
            }
        }
    }.map(::ranked)

    override fun search(
        request: SearchRequest,
        onRefreshed: (failure: Throwable?) -> Unit,
    ): Flow<PagingData<SearchResult>> = when (request.type) {
        SearchType.ANIME -> searchMedia(MediaType.ANIME, request, onRefreshed)
        SearchType.MANGA -> searchMedia(MediaType.MANGA, request, onRefreshed)
        SearchType.CHARACTERS -> searchPeople(PersonKind.CHARACTER, request, onRefreshed)
        SearchType.STAFF -> searchPeople(PersonKind.STAFF, request, onRefreshed)
        SearchType.STUDIOS -> searchPeople(PersonKind.STUDIO, request, onRefreshed)
    }

    /** Another title language is another order from A to Z, and so another list. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun searchMedia(
        type: MediaType,
        request: SearchRequest,
        onRefreshed: (failure: Throwable?) -> Unit,
    ): Flow<PagingData<SearchResult>> = options
        .map { it.displayAdultContent to request.sort.order(it.titleLanguage) }
        .distinctUntilChanged()
        .flatMapLatest { (showAdult, order) ->
            val search = MediaSearch(type, request.query, request.filters, order)
            val label = search.label(showAdult)
            searchList(label) { page -> remote.searchMedia(search, page, showAdult) }
                .pages(onRefreshed) { database.pagedListDao().media(label, showAdult) }
        }
        .map { found -> found.map { SearchResult.Media(it.position, it.media.toCard()) } }

    /** AniList marks no person as adult. The label says the option all the same, as every label does. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun searchPeople(
        kind: PersonKind,
        request: SearchRequest,
        onRefreshed: (failure: Throwable?) -> Unit,
    ): Flow<PagingData<SearchResult>> = showAdult
        .flatMapLatest { showAdult ->
            val label = pagedListLabel("search:${request.type}", showAdult, request.query)
            searchList(label) { page -> remote.searchPeople(kind, request.query, page) }
                .pages(onRefreshed) { database.pagedListDao().people(label) }
        }
        .map { found -> found.map { SearchResult.Person(it.position, it.person.toCard()) } }

    private val genresAndTags = CatalogueSnapshot(
        key = "genres-tags",
        serializer = StoredGenresAndTags.serializer(),
        ttl = CacheTtl.GenresAndTags,
        database = database,
        clock = clock,
        dispatchers = dispatchers,
    )

    override fun genresAndTags(): Flow<Cached<GenresAndTags>> =
        combine(genresAndTags.value { fetchGenresAndTags() }, showAdult) { stored, showAdult ->
            stored.mapValue { it.shown(showAdult) }
        }

    private suspend fun fetchGenresAndTags(): Result<StoredGenresAndTags> = remote.genres().fold(
        onSuccess = { genres -> remote.tags().map { StoredGenresAndTags(genres, it) } },
        onFailure = { Result.failure(it) },
    )

    /**
     * The [pages] of the list with or without adult media, whichever is shown. A screen keeps the items it has until
     * other ones are read, so when adult media are turned off, an empty list first takes theirs away.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`.
    private fun <T : Any> pagesByAdult(pages: (showAdult: Boolean) -> Flow<PagingData<T>>): Flow<PagingData<T>> =
        flow {
            var hadAdult = false
            val lists = showAdult.transformLatest { showAdult ->
                if (hadAdult && !showAdult) emit(PagingData.empty(StillLoading))
                hadAdult = showAdult
                emitAll(pages(showAdult))
            }
            emitAll(lists)
        }

    private fun searchList(label: String, fetch: suspend (page: Int) -> Result<CataloguePage>) =
        CatalogueList(label, CacheTtl.Search, database, clock, fetch = fetch)

    /** The whole list, a page at a time, read from [source]. */
    // `Pager`'s mediator is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
    @OptIn(ExperimentalPagingApi::class)
    private fun <T : Any> CatalogueList.pages(
        onRefreshed: (failure: Throwable?) -> Unit,
        source: () -> PagingSource<Int, T>,
    ): Flow<PagingData<T>> =
        Pager(CataloguePaging, remoteMediator = mediator(onRefreshed), pagingSourceFactory = source)
            .flow

    /** The row of a Season is the start of its chart as that opens, whose order is the same in every title language. */
    private fun LandingRow.list(showAdult: Boolean): CatalogueList {
        val season = season(currentSeason(clock, timeZone)) ?: return chartList(checkNotNull(chart), showAdult)
        return seasonList(SeasonalChart(season).list(TitleLanguage.ROMAJI), showAdult)
    }

    private fun chartList(chart: Chart, showAdult: Boolean) =
        list(chart.label(showAdult), chart.length) { page -> remote.chart(chart, page, showAdult) }

    private fun seasonList(season: SeasonList, showAdult: Boolean) =
        list(season.label(showAdult)) { page -> remote.season(season, page, showAdult) }

    private fun list(label: String, length: Int? = null, fetch: suspend (page: Int) -> Result<CataloguePage>) =
        if (length == null) {
            CatalogueList(label, CacheTtl.Charts, database, clock, fetch = fetch)
        } else {
            CatalogueList(label, CacheTtl.Charts, database, clock, maxItems = length, fetch = fetch)
        }
}

private fun ranked(titles: PagingData<PagedMedia>): PagingData<RankedTitle> =
    titles.map { RankedTitle(rank = it.position + 1, media = it.media.toCard()) }

/** So that the empty list of [PagingData.empty] doesn't read as one that has nothing in it. */
private val StillLoading = LoadStates(
    refresh = LoadState.Loading,
    prepend = LoadState.NotLoading(endOfPaginationReached = false),
    append = LoadState.NotLoading(endOfPaginationReached = false),
)

/** How many titles a row of the landing shows. */
private const val ROW_LENGTH = 15

/** The labels name stored rows, so they never change. */
private fun Chart.label(showAdult: Boolean): String = pagedListLabel(
    base = when (this) {
        Chart.TRENDING_ANIME -> "chart:ANIME:TRENDING"
        Chart.TRENDING_MANGA -> "chart:MANGA:TRENDING"
        Chart.POPULAR_ANIME -> "chart:ANIME:POPULAR"
        Chart.POPULAR_MANGA -> "chart:MANGA:POPULAR"
        Chart.POPULAR_MANHWA -> "chart:MANGA:POPULAR_MANHWA"
        Chart.TOP_100_ANIME -> "chart:ANIME:TOP_100"
        Chart.TOP_100_MANGA -> "chart:MANGA:TOP_100"
    },
    showAdult = showAdult,
)

/** It says the formats and the sort too: a Season in others is another list. */
private fun SeasonList.label(showAdult: Boolean): String = pagedListLabel(
    base = "season:${season.year}:${season.season}",
    showAdult = showAdult,
    filters = mapOf("format" to formats.map { it.name }, "sort" to listOf(order.name)),
)

/** The filters and the order are in the label, so a search with others is another list. */
private fun MediaSearch.label(showAdult: Boolean): String = pagedListLabel(
    base = "search:$type",
    showAdult = showAdult,
    query = query,
    filters = mapOf(
        "format" to filters.formats.map { it.name },
        "status" to filters.statuses.map { it.name },
        "from" to listOfNotNull(filters.fromYear?.toString()),
        "to" to listOfNotNull(filters.toYear?.toString()),
        "genre" to filters.genres,
        "genre_not" to filters.excludedGenres,
        "tag" to filters.tags,
        "tag_not" to filters.excludedTags,
        "country" to listOfNotNull(filters.country?.code),
        "library" to listOfNotNull(filters.library?.name),
        "sort" to listOf(order.name),
    ),
)

private val ShownType = Setting(
    name = "discover_type",
    default = MediaType.ANIME,
    storedValues = mapOf(MediaType.ANIME to "anime", MediaType.MANGA to "manga"),
)
