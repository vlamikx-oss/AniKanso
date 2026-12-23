// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.mapValue
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.CatalogueList
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.pagedListLabel
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import dev.vlamikx.anikanso.feature.discover.domain.ChartTitles
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

/** The Charts as paged lists in the database, one label each, which [remote] fills. */
@ContributesBinding(AppScope::class)
@Inject
internal class DiscoverRepositoryImpl(
    private val remote: DiscoverRemoteDataSource,
    private val database: AppDatabase,
    private val clock: Clock,
) : DiscoverRepository {

    private val options = database.viewerDao().optionValues()

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun row(chart: Chart, refresh: Boolean): Flow<Cached<ChartTitles>> {
        // Media with and without adult ones are two lists. The title language only changes how a list shows.
        val media = options.map { it.displayAdultContent }.distinctUntilChanged().flatMapLatest { showAdult ->
            list(chart, showAdult).firstMedia(ROW_LENGTH, showAdult, force = refresh)
        }
        return combine(media, options.map { it.titleLanguage }.distinctUntilChanged()) { row, titleLanguage ->
            row.mapValue { ChartTitles(it, titleLanguage) }
        }
    }

    private fun list(chart: Chart, showAdult: Boolean) = CatalogueList(
        label = pagedListLabel(chart.listName, showAdult),
        ttl = CacheTtl.Charts,
        database = database,
        clock = clock,
        fetch = { page -> remote.chart(chart, page, showAdult) },
    )
}

/** How many titles a row of the landing shows. */
private const val ROW_LENGTH = 15

/** What the Chart's label starts with. It names stored rows, so it never changes. */
private val Chart.listName: String
    get() = when (this) {
        Chart.TRENDING_ANIME -> "chart:ANIME:TRENDING"
    }
