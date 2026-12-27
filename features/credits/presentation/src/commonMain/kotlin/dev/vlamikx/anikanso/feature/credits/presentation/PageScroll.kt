// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue

/**
 * Where a page with tabs is scrolled to. The header is the first item of its [grid], and the tabs are the second one,
 * which stays at the top. The bar takes the name over once that is under it.
 */
@Stable
internal class PageScroll(val grid: LazyGridState, private var shown: CharacterTab? = null) {
    var barBottom by mutableFloatStateOf(0f)
    var nameBottom by mutableFloatStateOf(Float.POSITIVE_INFINITY)

    val showsTitle by derivedStateOf { headerIsGone || nameBottom <= barBottom }

    /** The tabs are at the top then, and stay there. */
    val headerIsGone by derivedStateOf { grid.firstVisibleItemIndex >= TABS }

    /** Where each tab was left, as an item and how far it is scrolled. */
    private val left = mutableMapOf<CharacterTab, Pair<Int, Int>>()

    /**
     * Call this whenever the page was composed with [tab], before it is laid out: earlier, the grid would still have the
     * other tab's items to scroll to. A tab that was scrolled goes on where it was left. Another
     * one starts below the tabs if they are at the top, and else leaves the header there.
     */
    fun onComposed(tab: CharacterTab) {
        val before = shown
        shown = tab
        if (before == null || before == tab) return
        left[before] = grid.firstVisibleItemIndex to grid.firstVisibleItemScrollOffset
        val (item, offset) = left[tab]?.takeIf { it.first >= TABS }
            ?: (TABS to 0).takeIf { headerIsGone }
            ?: return
        grid.requestScrollToItem(item, offset)
    }

    companion object {
        private const val TABS = 1

        /** A tab, an item and how far that is scrolled. */
        private const val PLACE_PARTS = 3

        /** Keeps the places with that of the [grid], for when someone comes back to the page. */
        fun saver(grid: LazyGridState): Saver<PageScroll, *> = listSaver(
            save = { page ->
                listOf(page.shown?.ordinal ?: -1) +
                    page.left.flatMap { (tab, at) -> listOf(tab.ordinal, at.first, at.second) }
            },
            restore = { saved ->
                PageScroll(grid, CharacterTab.entries.getOrNull(saved.first())).apply {
                    saved.drop(1).chunked(PLACE_PARTS).forEach { (tab, item, offset) ->
                        left[CharacterTab.entries[tab]] = item to offset
                    }
                }
            },
        )
    }
}
