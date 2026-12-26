// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaType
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
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart

/** Gives a row the states that the test sends to its [rowFlow], and records what the ViewModel asked for. */
internal class FakeDiscoverRepository : DiscoverRepository {

    private val rows = LandingRow.entries.associateWith { MutableSharedFlow<Cached<RowTitles>>(replay = 1) }

    /** The states of the first row, the one most tests look at. */
    val trending = rows.getValue(LandingRow.TRENDING_ANIME)

    /** One for each time a row was collected: which, and whether that was a refresh. */
    val loads = mutableListOf<Pair<LandingRow, Boolean>>()

    val charts = mutableListOf<Chart>()
    val chart = MutableStateFlow<PagingData<RankedTitle>>(PagingData.empty())

    /** Ends a refresh of the opened Chart. */
    var chartRefreshed: (failure: Throwable?) -> Unit = {}
        private set

    override val shownType = MutableStateFlow(MediaType.ANIME)
    var typeFailure: AppError? = null

    override val showAdult = MutableStateFlow(false)
    override val titleLanguage = MutableStateFlow(TitleLanguage.ENGLISH)
    override val staffNameLanguage = MutableStateFlow(StaffNameLanguage.ROMAJI_WESTERN)
    override val libraryStatuses = MutableStateFlow(LibraryStatuses(emptyMap(), isFetched = true))

    override suspend fun setShownType(type: MediaType): Result<Unit> {
        typeFailure?.let { return Result.failure(it) }
        shownType.value = type
        return Result.success(Unit)
    }

    override fun row(row: LandingRow, refresh: Boolean): Flow<Cached<RowTitles>> =
        rows.getValue(row).onStart { loads += row to refresh }

    override fun chart(chart: Chart, onRefreshed: (failure: Throwable?) -> Unit): Flow<PagingData<RankedTitle>> {
        charts += chart
        chartRefreshed = onRefreshed
        return this.chart
    }

    fun rowFlow(row: LandingRow): MutableSharedFlow<Cached<RowTitles>> = rows.getValue(row)

    /** The seasonal charts whose titles were asked for, in order. */
    val seasons = mutableListOf<SeasonalChart>()

    /** The one seasonal chart that wasn't left for another yet. */
    val openSeasons = mutableListOf<SeasonalChart>()
    val season = MutableStateFlow<PagingData<RankedTitle>>(PagingData.empty())

    /** Whether a seasonal chart gives what is in [season]. Otherwise it is still reading it. */
    var seasonsAnswer = true

    /** Ends a refresh of the last seasonal chart. */
    var seasonRefreshed: (failure: Throwable?) -> Unit = {}
        private set

    override fun season(
        chart: SeasonalChart,
        onRefreshed: (failure: Throwable?) -> Unit,
    ): Flow<PagingData<RankedTitle>> = season
        .onStart {
            seasons += chart
            openSeasons += chart
            seasonRefreshed = onRefreshed
            if (!seasonsAnswer) awaitCancellation()
        }
        .onCompletion { openSeasons -= chart }

    /** What a search can filter by, and how often it was asked for. */
    val genresAndTags = MutableSharedFlow<Cached<GenresAndTags>>(replay = 1)
    var genreLoads = 0
        private set

    override fun genresAndTags(): Flow<Cached<GenresAndTags>> = genresAndTags.onStart { genreLoads++ }

    /** The searches whose results were asked for, in order. */
    val searches = mutableListOf<SearchRequest>()

    /** The one search that wasn't left for another yet. */
    val openSearches = mutableListOf<SearchRequest>()
    val found = MutableStateFlow<PagingData<SearchResult>>(PagingData.empty())

    /** Whether a search gives what is [found]. Otherwise it is still reading it. */
    var searchesAnswer = true

    /** Ends a refresh of the last search. */
    var searchRefreshed: (failure: Throwable?) -> Unit = {}
        private set

    override fun search(
        request: SearchRequest,
        onRefreshed: (failure: Throwable?) -> Unit,
    ): Flow<PagingData<SearchResult>> = found
        .onStart {
            searches += request
            openSearches += request
            searchRefreshed = onRefreshed
            if (!searchesAnswer) awaitCancellation()
        }
        .onCompletion { openSearches -= request }
}
