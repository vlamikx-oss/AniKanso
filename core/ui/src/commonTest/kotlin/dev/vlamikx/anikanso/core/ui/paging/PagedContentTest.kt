// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.paging

import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.LoadStates
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.ui.LoadFailure
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a list shows for each of Paging's load states. */
class PagedContentTest {

    private val idle = LoadState.NotLoading(endOfPaginationReached = false)
    private val ended = LoadState.NotLoading(endOfPaginationReached = true)
    private val offline = LoadState.Error(AppError.Network())

    @Test
    fun withoutItemsItLoadsOrSaysWhyItCannot() {
        assertEquals(PagedContent.Loading, states().toContent(itemCount = 0))
        assertEquals(PagedContent.Loading, states(refresh = LoadState.Loading).toContent(itemCount = 0))
        assertEquals(
            PagedContent.Failed(LoadFailure.Offline),
            states(refresh = offline).toContent(itemCount = 0),
        )
        // Room itself couldn't be read.
        assertEquals(
            PagedContent.Failed(LoadFailure.Other),
            states(source = LoadState.Error(AppError.Unknown())).toContent(itemCount = 0),
        )
    }

    /** Its first items are all hidden, so it went on by itself. */
    @Test
    fun anEmptyListWhoseNextPageFailedSaysWhy() {
        val shown = states(append = offline).toContent(itemCount = 0)
        assertEquals(PagedContent.Failed(LoadFailure.Offline), shown)
    }

    @Test
    fun aListThatEndedWithNothingInItIsEmpty() {
        assertEquals(PagedContent.Empty, states(append = ended).toContent(itemCount = 0))
    }

    @Test
    fun itemsStayThroughARefreshAndItsFailure() {
        for (refresh in listOf(idle, LoadState.Loading, offline)) {
            assertEquals(PagedContent.Items(ListEnd.Nothing), states(refresh).toContent(itemCount = 40))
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
            assertEquals(PagedContent.Items(end), states(append = append).toContent(itemCount = 40), "$append")
        }
    }

    /** The next page waits until an old list is new again, so its end tells how that goes. */
    @Test
    fun theEndOfWhatIsStoredSaysHowTheRefreshGoes() {
        val ends = mapOf(LoadState.Loading to ListEnd.LoadingMore, offline to ListEnd.LoadMoreFailed)
        for ((refresh, end) in ends) {
            assertEquals(
                PagedContent.Items(end),
                states(refresh, sourceAppend = ended).toContent(itemCount = 50),
                "$refresh",
            )
        }
        // The whole list is there.
        assertEquals(
            PagedContent.Items(ListEnd.Nothing),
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
