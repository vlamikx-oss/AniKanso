// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.CatalogueList
import dev.vlamikx.anikanso.core.database.pagedListLabel
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlin.time.Clock

/** The Charts as paged lists in the database, one label each, which [remote] fills. */
@ContributesBinding(AppScope::class)
@Inject
internal class DiscoverRepositoryImpl(
    private val remote: DiscoverRemoteDataSource,
    private val database: AppDatabase,
    private val clock: Clock,
) : DiscoverRepository {

    override fun row(chart: Chart, refresh: Boolean): Flow<Cached<List<MediaCard>>> =
        list(chart).firstMedia(ROW_LENGTH, SHOW_ADULT, force = refresh)

    private fun list(chart: Chart) = CatalogueList(
        label = pagedListLabel(chart.listName, SHOW_ADULT),
        ttl = CacheTtl.Charts,
        database = database,
        clock = clock,
        fetch = { page -> remote.chart(chart, page, SHOW_ADULT) },
    )
}

/** How many titles a row of the landing shows. */
private const val ROW_LENGTH = 15

/** Discover treats everyone as a Guest for now, and a Guest never sees adult media. */
private const val SHOW_ADULT = false

/** What the Chart's label starts with. It names stored rows, so it never changes. */
private val Chart.listName: String
    get() = when (this) {
        Chart.TRENDING_ANIME -> "chart:ANIME:TRENDING"
    }
