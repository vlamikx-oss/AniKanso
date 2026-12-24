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
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.common.mapValue
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.CatalogueList
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.database.CataloguePaging
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.pagedListLabel
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.discover.domain.RowTitles
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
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
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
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
) : DiscoverRepository {

    private val options = database.viewerDao().optionValues()

    /** Media with and without adult ones are two lists. The title language only changes how a list shows. */
    override val showAdult: Flow<Boolean> = options.map { it.displayAdultContent }.distinctUntilChanged()

    override val titleLanguage: Flow<TitleLanguage> = options.map { it.titleLanguage }.distinctUntilChanged()

    override val staffNameLanguage: Flow<StaffNameLanguage> =
        options.map { it.staffNameLanguage }.distinctUntilChanged()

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
        }.map { titles -> titles.map { RankedTitle(rank = it.position + 1, media = it.media.toCard()) } }

    override fun search(
        type: SearchType,
        query: String,
        onRefreshed: (failure: Throwable?) -> Unit,
    ): Flow<PagingData<SearchResult>> = pagesByAdult { showAdult ->
        val label = pagedListLabel("search:$type", showAdult, query)
        fun media(mediaType: MediaType) =
            searchList(label) { page -> remote.searchMedia(mediaType, query, page, showAdult) }
                .pages(onRefreshed) { database.pagedListDao().media(label, showAdult) }
                .map { found -> found.map<_, SearchResult> { SearchResult.Media(it.position, it.media.toCard()) } }

        // AniList marks no person as adult. The label says the option all the same, as every label does.
        fun people(kind: PersonKind) = searchList(label) { page -> remote.searchPeople(kind, query, page) }
            .pages(onRefreshed) { database.pagedListDao().people(label) }
            .map { found -> found.map<_, SearchResult> { SearchResult.Person(it.position, it.person.toCard()) } }

        when (type) {
            SearchType.ANIME -> media(MediaType.ANIME)
            SearchType.MANGA -> media(MediaType.MANGA)
            SearchType.CHARACTERS -> people(PersonKind.CHARACTER)
            SearchType.STAFF -> people(PersonKind.STAFF)
            SearchType.STUDIOS -> people(PersonKind.STUDIO)
        }
    }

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

    private fun LandingRow.list(showAdult: Boolean): CatalogueList = when (this) {
        LandingRow.POPULAR_THIS_SEASON -> seasonList(currentSeason(), showAdult)

        LandingRow.UPCOMING_NEXT_SEASON -> seasonList(currentSeason().next(), showAdult)

        // Every row by name, so that a new one has to say where its titles come from.
        LandingRow.TRENDING_ANIME, LandingRow.POPULAR_ANIME, LandingRow.TOP_100_ANIME, LandingRow.TRENDING_MANGA,
        LandingRow.POPULAR_MANGA, LandingRow.POPULAR_MANHWA, LandingRow.TOP_100_MANGA,
        -> chartList(checkNotNull(chart), showAdult)
    }

    private fun currentSeason(): Season {
        val today = clock.now().toLocalDateTime(timeZone()).date
        return Season.of(today.year, today.month.number)
    }

    private fun chartList(chart: Chart, showAdult: Boolean) =
        list(chart.label(showAdult), chart.length) { page -> remote.chart(chart, page, showAdult) }

    private fun seasonList(season: Season, showAdult: Boolean) =
        list(season.label(showAdult)) { page -> remote.season(season, page, showAdult) }

    private fun list(label: String, length: Int? = null, fetch: suspend (page: Int) -> Result<CataloguePage>) =
        if (length == null) {
            CatalogueList(label, CacheTtl.Charts, database, clock, fetch = fetch)
        } else {
            CatalogueList(label, CacheTtl.Charts, database, clock, maxItems = length, fetch = fetch)
        }
}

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
private fun Season.label(showAdult: Boolean): String = pagedListLabel(
    base = "season:$year:$season",
    showAdult = showAdult,
    filters = mapOf("format" to SeasonFormats.map { it.name }, "sort" to listOf("POPULARITY")),
)

private val ShownType = Setting(
    name = "discover_type",
    default = MediaType.ANIME,
    storedValues = mapOf(MediaType.ANIME to "anime", MediaType.MANGA to "manga"),
)
