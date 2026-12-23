// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.LoadStates
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.ui.LoadFailure
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a Chart shows for each of Paging's load states. */
class ChartContentTest {

    private val idle = LoadState.NotLoading(endOfPaginationReached = false)
    private val ended = LoadState.NotLoading(endOfPaginationReached = true)
    private val offline = LoadState.Error(AppError.Network())

    @Test
    fun withoutTitlesItLoadsOrSaysWhyItCannot() {
        assertEquals(ChartContent.Loading, states().toContent(itemCount = 0))
        assertEquals(ChartContent.Loading, states(refresh = LoadState.Loading).toContent(itemCount = 0))
        assertEquals(
            ChartContent.Failed(LoadFailure.Offline),
            states(refresh = offline).toContent(itemCount = 0),
        )
        // Room itself couldn't be read.
        assertEquals(
            ChartContent.Failed(LoadFailure.Other),
            states(source = LoadState.Error(AppError.Unknown())).toContent(itemCount = 0),
        )
    }

    @Test
    fun aChartWithNothingInItFailed() {
        assertEquals(ChartContent.Failed(LoadFailure.Other), states(append = ended).toContent(itemCount = 0))
    }

    @Test
    fun titlesStayThroughARefreshAndItsFailure() {
        for (refresh in listOf(idle, LoadState.Loading, offline)) {
            assertEquals(ChartContent.Titles(ListEnd.Nothing), states(refresh).toContent(itemCount = 40))
        }
    }

    @Test
    fun theEndSaysWhatTheNextPageDoes() {
        val ends = mapOf(
            idle to ListEnd.Nothing,
            ended to ListEnd.Nothing,
            LoadState.Loading to ListEnd.LoadingMore,
            offline to ListEnd.LoadMoreFailed,
        )
        for ((append, end) in ends) {
            assertEquals(ChartContent.Titles(end), states(append = append).toContent(itemCount = 40), "$append")
        }
    }

    /** The next page waits until an old list is new again, so its end tells how that goes. */
    @Test
    fun theEndOfWhatIsStoredSaysHowTheRefreshGoes() {
        val ends = mapOf(LoadState.Loading to ListEnd.LoadingMore, offline to ListEnd.LoadMoreFailed)
        for ((refresh, end) in ends) {
            assertEquals(
                ChartContent.Titles(end),
                states(refresh, sourceAppend = ended).toContent(itemCount = 50),
                "$refresh",
            )
        }
        // The whole Chart is there.
        assertEquals(
            ChartContent.Titles(ListEnd.Nothing),
            states(refresh = offline, append = ended, sourceAppend = ended).toContent(itemCount = 100),
        )
    }

    /** The states of a list whose first page and next pages AniList gives, and that Room, the [source], gives at once. */
    private fun states(
        refresh: LoadState = idle,
        append: LoadState = idle,
        source: LoadState = idle,
        sourceAppend: LoadState = idle,
    ) = CombinedLoadStates(
        refresh = refresh,
        prepend = ended,
        append = append,
        source = LoadStates(refresh = source, prepend = ended, append = sourceAppend),
        mediator = LoadStates(refresh = refresh, prepend = ended, append = append),
    )
}
