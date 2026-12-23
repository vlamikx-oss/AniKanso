// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Immutable
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure

/**
 * What the screen of [chart] shows, apart from its titles: those are Paging's, so the ViewModel gives them in a stream
 * of their own (ADR-0054). [look] is null until it has been read from the device, which is quick. [refreshing] is while
 * someone waits for newer titles.
 */
@Immutable
internal data class ChartState(val chart: Chart, val look: ChartLook? = null, val refreshing: Boolean = false)

/** How the titles are drawn, and the language they are named in. */
@Immutable
internal data class ChartLook(val layout: ListLayout, val titleLanguage: TitleLanguage)

/** What the screen of a Chart reports to its ViewModel. */
internal sealed interface ChartEvent {

    /** Fetch the Chart again from its start, however new it is. */
    data object Refresh : ChartEvent

    data object BackClicked : ChartEvent
}

internal sealed interface ChartSideEffect {

    /** The list has to load again: only the one who shows Paging's items can tell it to. */
    data object ReloadTitles : ChartSideEffect

    /** The refresh someone asked for failed, and the list still shows what it did. */
    data class RefreshFailed(val failure: LoadFailure) : ChartSideEffect

    data object GoBack : ChartSideEffect
}

/** What the list of a Chart shows, by Paging's load states. */
@Immutable
internal sealed interface ChartContent {
    /** Nothing is stored yet, and it's being fetched. */
    data object Loading : ChartContent

    /** Nothing is stored, and it couldn't be fetched. */
    data class Failed(val failure: LoadFailure) : ChartContent

    /** The titles there are, and [end] below the last one. A failed refresh doesn't take them away. */
    data class Titles(val end: ListEnd) : ChartContent
}

/** The end of a list of titles that may go on. */
internal enum class ListEnd { Nothing, LoadingMore, LoadMoreFailed }

/** What a list with [itemCount] titles shows. */
internal fun CombinedLoadStates.toContent(itemCount: Int): ChartContent {
    if (itemCount > 0) return ChartContent.Titles(listEnd())
    val failed = (mediator?.refresh as? LoadState.Error) ?: (source.refresh as? LoadState.Error)
    return when {
        failed != null -> ChartContent.Failed(LoadFailure.of(failed.error))

        // No Chart is ever empty, so AniList's answer was broken.
        refresh is LoadState.NotLoading && append.endOfPaginationReached -> ChartContent.Failed(LoadFailure.Other)

        else -> ChartContent.Loading
    }
}

/**
 * What the next page does. An old list is fetched again from its start before AniList is asked for more of it, and
 * Paging holds the next page back until that went well. So once the titles on the device have all been read, the end
 * says how that goes.
 */
private fun CombinedLoadStates.listEnd(): ListEnd {
    val waitsForRefresh = source.append.endOfPaginationReached && !append.endOfPaginationReached
    val next = mediator?.append
    return when {
        append is LoadState.Error -> ListEnd.LoadMoreFailed

        // Reading the next titles from the device takes no time worth showing.
        next is LoadState.Loading -> ListEnd.LoadingMore

        waitsForRefresh && mediator?.refresh is LoadState.Error -> ListEnd.LoadMoreFailed

        waitsForRefresh && mediator?.refresh is LoadState.Loading -> ListEnd.LoadingMore

        else -> ListEnd.Nothing
    }
}
