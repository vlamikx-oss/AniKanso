// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.profile.domain.ProfileViewer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** What Profile shows, which depends on who is using the app. */
@Immutable
internal sealed interface ProfileState {

    /** Nobody is logged in: the login card. */
    data object Guest : ProfileState

    /** The Viewer's page, also while their Session is [lapsed]. */
    data class Viewer(
        val lapsed: Boolean = false,
        /** Null until the first Sync has stored them. */
        val viewer: ProfileViewer? = null,
        val stats: StatsContent = StatsContent.Loading,
        /** The first favourite anime on the device, for the row that opens the Favourites. */
        val favourites: ImmutableList<MediaCard> = persistentListOf(),
        /** While someone waits for newer Stats. */
        val refreshing: Boolean = false,
    ) : ProfileState
}

/** The place of the two cards. */
@Immutable
internal sealed interface StatsContent {
    /** Nothing is stored yet, and it's being fetched. */
    data object Loading : StatsContent

    /** Nothing is stored, and it couldn't be fetched. */
    data class Failed(val failure: LoadFailure) : StatsContent

    /** Nothing is stored, and a lapsed Session can't fetch it. The banner says what to do. */
    data object Missing : StatsContent

    /** The totals of each type. A later failure doesn't take them away. */
    data class Loaded(val anime: Totals, val manga: Totals) : StatsContent
}

/** The totals of one type, as AniList counts them. */
@Immutable
internal data class Totals(
    val titles: Int,
    /** The minutes watched of anime, or the chapters read of manga. */
    val amount: Int,
    /** Raw, 0 to 100, and 0 when nothing is scored. */
    val meanScore: Double,
)

/** What Profile reports to its ViewModel. */
internal sealed interface ProfileEvent {

    /** Profile came on screen, for the first time or again. Old Stats are fetched again then. */
    data object Shown : ProfileEvent

    /** Fetch the Stats again, however new they are. */
    data object Refresh : ProfileEvent

    /** Try again, after nothing could be loaded. */
    data object Retry : ProfileEvent

    data object SettingsClicked : ProfileEvent

    data object LogInClicked : ProfileEvent

    data object OpenOnAniListClicked : ProfileEvent

    data object FavouritesClicked : ProfileEvent

    /** The card of the [type]. */
    data class StatsClicked(val type: MediaType) : ProfileEvent
}

internal sealed interface ProfileSideEffect {

    /** The refresh someone asked for failed, and the cards still show what they did. */
    data class RefreshFailed(val failure: LoadFailure) : ProfileSideEffect

    /** A refresh needs the Viewer to log in again first. */
    data object LogInToRefresh : ProfileSideEffect

    data object OpenSettings : ProfileSideEffect

    data object OpenLogin : ProfileSideEffect

    data object OpenFavourites : ProfileSideEffect

    data class OpenStats(val type: MediaType) : ProfileSideEffect

    /** Open the Viewer's page on anilist.co in the browser. */
    data class OpenPage(val url: String) : ProfileSideEffect
}
