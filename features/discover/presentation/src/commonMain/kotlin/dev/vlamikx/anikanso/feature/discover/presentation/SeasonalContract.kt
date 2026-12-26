// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.discover.domain.OLDEST_SEASON_YEAR
import dev.vlamikx.anikanso.feature.discover.domain.SeasonSort
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart

/**
 * What the seasonal chart shows, apart from its titles: those are Paging's, so the ViewModel gives them in a stream of
 * their own (ADR-0054).
 *
 * The titles are those of [chart]. Its Season can be any from [OLDEST_SEASON_YEAR] to [newestYear]. [look] is null until
 * it has been read from the device, which is quick. [refreshing] is while someone waits for newer titles.
 * [library] is null for a Guest.
 */
@Immutable
internal data class SeasonalState(
    val chart: SeasonalChart,
    val newestYear: Int,
    val look: ChartLook? = null,
    val refreshing: Boolean = false,
    val library: ViewerLibrary? = null,
) {
    /** The Season before the shown one, or null at the oldest. */
    val previous: Season? get() = chart.season.previous().takeIf { it.year >= OLDEST_SEASON_YEAR }

    /** The Season after the shown one, or null at the newest. */
    val next: Season? get() = chart.season.next().takeIf { it.year <= newestYear }
}

/** What the seasonal chart reports to its ViewModel. */
internal sealed interface SeasonalEvent {

    /** Open the anime [mediaId]. */
    data class MediaClicked(val mediaId: Int) : SeasonalEvent

    /** Step to the Season before the shown one. */
    data object PreviousClicked : SeasonalEvent

    /** Step to the Season after the shown one. */
    data object NextClicked : SeasonalEvent

    /** Jump to [season]. */
    data class SeasonPicked(val season: Season) : SeasonalEvent

    /** Take the anime of [format] in or out. The last format stays in. */
    data class FormatToggled(val format: MediaFormat) : SeasonalEvent

    data class SortPicked(val sort: SeasonSort) : SeasonalEvent

    /** Fetch the titles again from their start, however new they are. */
    data object Refresh : SeasonalEvent

    data object BackClicked : SeasonalEvent
}

internal sealed interface SeasonalSideEffect {

    data class OpenMedia(val mediaId: Int) : SeasonalSideEffect

    /** The list has to load again: only the one who shows Paging's items can tell it to. */
    data object ReloadTitles : SeasonalSideEffect

    /** The refresh someone asked for failed, and the list still shows what it did. */
    data class RefreshFailed(val failure: LoadFailure) : SeasonalSideEffect

    data object GoBack : SeasonalSideEffect
}
