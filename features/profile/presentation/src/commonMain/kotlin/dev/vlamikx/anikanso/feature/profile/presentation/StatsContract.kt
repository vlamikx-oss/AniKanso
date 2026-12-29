// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.profile.domain.TypeStats

/** What the Stats of one [type] show, which depends on who is using the app. */
@Immutable
internal sealed interface StatsState {

    val type: MediaType

    /** Nobody is logged in: the login card. */
    data class Guest(override val type: MediaType) : StatsState

    /** The Viewer's Stats, also while their Session is [lapsed]. */
    data class Viewer(
        override val type: MediaType,
        val lapsed: Boolean = false,
        val overview: OverviewContent = OverviewContent.Loading,
        /** While someone waits for newer Stats. */
        val refreshing: Boolean = false,
    ) : StatsState
}

/** What the Overview shows below the tabs. */
@Immutable
internal sealed interface OverviewContent {
    /** Nothing is stored yet, and it's being fetched. */
    data object Loading : OverviewContent

    /** Nothing is stored, and it couldn't be fetched. */
    data class Failed(val failure: LoadFailure) : OverviewContent

    /** Nothing is stored, and a lapsed Session can't fetch it. The banner says what to do. */
    data object Missing : OverviewContent

    /** The Library has no titles of the type. */
    data object Empty : OverviewContent

    /** The totals and the charts. A later failure doesn't take them away. */
    data class Loaded(
        /** In the order of the Overview. */
        val stats: TypeStats,
        /** The scale that the buckets of the scores are on. */
        val bucketFormat: ScoreFormat,
        /** How the Viewer's scores and their means show. */
        val scoreFormat: ScoreFormat,
    ) : OverviewContent
}

/** What the Stats report to their ViewModel. */
internal sealed interface StatsEvent {

    /** The Stats came on screen, for the first time or again. Old ones are fetched again then. */
    data object Shown : StatsEvent

    /** Fetch the Stats again, however new they are. */
    data object Refresh : StatsEvent

    /** Try again, after nothing could be loaded. */
    data object Retry : StatsEvent

    data object LogInClicked : StatsEvent

    data object BackClicked : StatsEvent
}

internal sealed interface StatsSideEffect {

    /** The refresh someone asked for failed, and the charts still show what they did. */
    data class RefreshFailed(val failure: LoadFailure) : StatsSideEffect

    /** A refresh needs the Viewer to log in again first. */
    data object LogInToRefresh : StatsSideEffect

    data object OpenLogin : StatsSideEffect

    data object GoBack : StatsSideEffect
}
