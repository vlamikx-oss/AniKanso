// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import dev.vlamikx.anikanso.feature.discover.domain.ChartTitles
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onStart

/** Gives a row the states that the test sends to [rows], and records what the ViewModel asked for. */
internal class FakeDiscoverRepository : DiscoverRepository {

    val rows = MutableSharedFlow<Cached<ChartTitles>>(replay = 1)

    /** One for each time a row was collected: whether that was a refresh. */
    val loads = mutableListOf<Boolean>()

    override fun row(chart: Chart, refresh: Boolean): Flow<Cached<ChartTitles>> = rows.onStart { loads += refresh }
}
