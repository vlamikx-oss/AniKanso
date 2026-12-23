// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** What Discover's landing shows: a row for each Chart. [refreshing] is while someone waits for newer rows. */
@Immutable
internal data class DiscoverState(
    val rows: ImmutableList<ChartRow> = Chart.entries.map { ChartRow(it) }.toImmutableList(),
    val refreshing: Boolean = false,
)

/** The row of [chart]. Each row loads and fails on its own. */
@Immutable
internal data class ChartRow(val chart: Chart, val content: RowContent = RowContent.Loading)

@Immutable
internal sealed interface RowContent {
    /** Nothing is stored yet, and it's being fetched or waits to be scrolled to. */
    data object Loading : RowContent

    /** Nothing is stored, and it couldn't be fetched. */
    data class Failed(val failure: LoadFailure) : RowContent

    /** The start of the Chart, named in [titleLanguage]. A later failure doesn't take it away. */
    data class Loaded(val media: ImmutableList<MediaCard>, val titleLanguage: TitleLanguage) : RowContent
}

/** What the landing reports to its ViewModel. */
internal sealed interface DiscoverEvent {

    /** The rows of [charts] are the ones on screen now. A row loads once it is. */
    data class RowsOnScreen(val charts: Set<Chart>) : DiscoverEvent

    /** Try the row of [chart] again, after it failed. */
    data class Retry(val chart: Chart) : DiscoverEvent

    /** Fetch the rows on screen again, however new they are. */
    data object Refresh : DiscoverEvent
}

internal sealed interface DiscoverSideEffect {

    /** The refresh someone asked for failed, and the rows still show what they did. */
    data class RefreshFailed(val failure: LoadFailure) : DiscoverSideEffect
}
