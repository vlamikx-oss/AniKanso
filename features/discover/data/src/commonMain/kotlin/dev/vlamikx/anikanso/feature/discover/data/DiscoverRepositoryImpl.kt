// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingData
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
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.discover.domain.RowTitles
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * The Charts and the Seasons as paged lists in the database, one label each, which [remote] fills. A row and the Chart
 * it is the start of are the same list, so neither fetches the first page again after the other. The shown type is a
 * Setting of Discover's own, in [settings] (ADR-0057).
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
    private val showAdult = options.map { it.displayAdultContent }.distinctUntilChanged()

    override val titleLanguage: Flow<TitleLanguage> = options.map { it.titleLanguage }.distinctUntilChanged()

    override val shownType: Flow<MediaType> = settings.value(ShownType)

    override suspend fun setShownType(type: MediaType): Result<Unit> = settings.set(ShownType, type)

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun row(row: LandingRow, refresh: Boolean): Flow<Cached<RowTitles>> {
        val media = showAdult.flatMapLatest { showAdult ->
            row.list(showAdult).firstMedia(ROW_LENGTH, showAdult, force = refresh)
        }
        return combine(media, titleLanguage) { titles, titleLanguage ->
            titles.mapValue { RowTitles(it, titleLanguage) }
        }
    }

    // `flatMapLatest` and `Pager`'s mediator. Every opt-in is allowed where an API needs it (ADR-0014).
    @OptIn(ExperimentalCoroutinesApi::class, ExperimentalPagingApi::class)
    override fun chart(chart: Chart, onRefreshed: (failure: Throwable?) -> Unit): Flow<PagingData<RankedTitle>> =
        showAdult.flatMapLatest { showAdult ->
            Pager(
                config = CataloguePaging,
                remoteMediator = chartList(chart, showAdult).mediator(onRefreshed),
                pagingSourceFactory = { database.pagedListDao().media(chart.label(showAdult), showAdult) },
            ).flow
        }.map { titles -> titles.map { RankedTitle(rank = it.position + 1, media = it.media.toCard()) } }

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
