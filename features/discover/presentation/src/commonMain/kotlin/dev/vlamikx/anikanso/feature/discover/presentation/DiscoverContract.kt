// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * What Discover's landing shows: the [rows] of [type]. There are none until the type has been read from the settings
 * file, which is quick. [refreshing] is while someone waits for newer rows. [library] is null for a Guest.
 */
@Immutable
internal data class DiscoverState(
    val type: MediaType? = null,
    val rows: ImmutableList<ShownRow> = persistentListOf(),
    val refreshing: Boolean = false,
    val library: ViewerLibrary? = null,
)

/** One [row] and what it shows. Each row loads and fails on its own. */
@Immutable
internal data class ShownRow(val row: LandingRow, val content: RowContent = RowContent.Loading)

@Immutable
internal sealed interface RowContent {
    /** Nothing is stored yet, and it's being fetched or waits to be scrolled to. */
    data object Loading : RowContent

    /** Nothing is stored, and it couldn't be fetched. */
    data class Failed(val failure: LoadFailure) : RowContent

    /** The start of the row's list, named in [titleLanguage]. A later failure doesn't take it away. */
    data class Loaded(val media: ImmutableList<MediaCard>, val titleLanguage: TitleLanguage) : RowContent
}

/** What the landing reports to its ViewModel. */
internal sealed interface DiscoverEvent {

    /** Open the anime or manga [mediaId]. */
    data class MediaClicked(val mediaId: Int) : DiscoverEvent

    /** The switch was set to [type]. */
    data class TypePicked(val type: MediaType) : DiscoverEvent

    /** Open the search, on the shown type. */
    data object SearchClicked : DiscoverEvent

    /** The [rows] on screen now. A row loads once it is among them. */
    data class RowsOnScreen(val rows: Set<LandingRow>) : DiscoverEvent

    /** Try [row] again, after it failed. */
    data class Retry(val row: LandingRow) : DiscoverEvent

    /** Fetch the rows on screen again, however new they are. */
    data object Refresh : DiscoverEvent

    /** Open all of the list that [row] is the start of. */
    data class SeeAllClicked(val row: LandingRow) : DiscoverEvent
}

internal sealed interface DiscoverSideEffect {

    data class OpenMedia(val mediaId: Int) : DiscoverSideEffect

    /** The refresh someone asked for failed, and the rows still show what they did. */
    data class RefreshFailed(val failure: LoadFailure) : DiscoverSideEffect

    data class OpenChart(val chart: Chart) : DiscoverSideEffect

    data class OpenSeason(val season: Season) : DiscoverSideEffect

    data class OpenSearch(val type: SearchType) : DiscoverSideEffect
}
