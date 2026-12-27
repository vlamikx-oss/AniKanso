// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.home.domain.HomeSection
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlin.time.Instant

/** What Home shows, which depends on who is using the app. */
@Immutable
internal sealed interface HomeState {

    /** Nobody is logged in: the login card. */
    data object Guest : HomeState

    /** The Viewer's page, also while their Session is [lapsed]. */
    data class Viewer(
        /** The time, to the minute, which the countdowns count from. */
        val now: Instant,
        val lapsed: Boolean = false,
        /** Whether [content] is what the database says. It isn't at first, for a moment. */
        val read: Boolean = false,
        val layout: ListLayout = ListLayout.Standard,
        val content: HomeContent = HomeContent.Loading,
        /** The sections that show all of their rows. */
        val unfolded: ImmutableSet<HomeSection> = persistentSetOf(),
        /** While someone waits for the Sync they asked for. */
        val refreshing: Boolean = false,
        /** How many changes AniList doesn't have, once one has waited a minute. */
        val waitingChanges: Int = 0,
    ) : HomeState
}

/** What is under the top bar for a Viewer. */
@Immutable
internal sealed interface HomeContent {

    /** The Library has never been fetched, and that is being done or about to be. Or it hasn't been read yet. */
    data object Loading : HomeContent

    /** The Library has never been fetched, and trying to failed. Without [canRetry] only a new login helps. */
    data class Failed(val canRetry: Boolean) : HomeContent

    /** The Library has nothing. */
    data object Empty : HomeContent

    /** The Library has nothing to go on with now, nor anything that airs. */
    data object CaughtUp : HomeContent

    /** The sections that have something, in their order. A failed Sync doesn't take them away. */
    data class Loaded(val sections: ImmutableList<ShownSection>) : HomeContent
}

/** The rows of a [section], of which there is one at least. */
@Immutable
internal data class ShownSection(val section: HomeSection, val items: ImmutableList<LibraryItem>)

/** What the user can do on Home. */
internal sealed interface HomeEvent {

    data object LogInClicked : HomeEvent

    data object BrowseDiscoverClicked : HomeEvent

    data class TitleClicked(val mediaId: Int) : HomeEvent

    data class EditClicked(val mediaId: Int) : HomeEvent

    /** One more episode or chapter. */
    data class PlusOneClicked(val mediaId: Int) : HomeEvent

    /** Show all rows of the [section], or only the first ones again. */
    data class SectionToggled(val section: HomeSection) : HomeEvent

    /** Sync now, with an indicator over what is shown. */
    data object Refresh : HomeEvent

    /** Sync now, after the Library couldn't be loaded. */
    data object Retry : HomeEvent

    /** Home came on screen: at the start, from another screen, or with the app's window. */
    data object Shown : HomeEvent

    /** Home went off screen. Turning or folding the device isn't that. */
    data object Left : HomeEvent

    /** Home came on screen, or has been there for another minute. */
    data object MinutePassed : HomeEvent
}

internal sealed interface HomeSideEffect {

    data object OpenLogin : HomeSideEffect

    data object OpenDiscover : HomeSideEffect

    data class OpenMedia(val mediaId: Int) : HomeSideEffect

    data class OpenEditEntry(val mediaId: Int) : HomeSideEffect

    /** A +1 completed the entry of [title]. One that isn't [scored] can be now. */
    data class Completed(val mediaId: Int, val title: String, val scored: Boolean) : HomeSideEffect
}
