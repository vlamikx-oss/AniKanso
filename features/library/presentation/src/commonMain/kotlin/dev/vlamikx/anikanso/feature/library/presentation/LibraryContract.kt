// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.library.domain.TabCount
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlin.time.Instant

/** What the Library shows, which depends on who is using the app. */
@Immutable
internal sealed interface LibraryState {

    /** Nobody is logged in: the login card. */
    data object Guest : LibraryState

    /** The Viewer's page, also while their Session is [lapsed]. */
    data class Viewer(
        /** The time, to the minute, which the countdowns count from. */
        val now: Instant,
        val lapsed: Boolean = false,
        /** What the switch shows. Null until the type last used has been read. */
        val type: MediaType? = null,
        /** What the rows of every tab are sorted by. */
        val sort: LibrarySort = LibrarySort(),
        val layout: ListLayout = ListLayout.Standard,
        val content: LibraryContent = LibraryContent.Loading,
        /** While someone waits for the Sync they asked for. */
        val refreshing: Boolean = false,
        /** How many changes AniList doesn't have, once one has waited a minute. */
        val waitingChanges: Int = 0,
        /** The open search, whose field and chips are in the place of the switch. Null while it is closed. */
        val search: LibrarySearchState? = null,
    ) : LibraryState
}

/** What is under the switch. */
@Immutable
internal sealed interface LibraryContent {

    /** The rows that show. */
    val items: ImmutableList<LibraryItem> get() = persistentListOf()

    /** The Library has never been fetched, and that is being done or about to be. */
    data object Loading : LibraryContent

    /** The Library has never been fetched, and trying to failed. Without [canRetry] only a new login helps. */
    data class Failed(val canRetry: Boolean) : LibraryContent

    /** The Library has nothing of this type. */
    data object Empty : LibraryContent

    /** The [tabs], and the [items] of the [selected] one. A failure doesn't take them away. */
    data class Loaded(
        val tabs: ImmutableList<TabCount>,
        val selected: LibraryTab,
        override val items: ImmutableList<LibraryItem>,
    ) : LibraryContent

    /** The [items] that [search] finds, in place of the tabs. */
    data class Found(val search: LibrarySearch, override val items: ImmutableList<LibraryItem>) : LibraryContent
}

/** What the user can do in the Library. */
internal sealed interface LibraryEvent {

    data class TypePicked(val type: MediaType) : LibraryEvent

    data class TabPicked(val tab: LibraryTab) : LibraryEvent

    /** Sorts by [key], or the other way round when the rows are already sorted by it. */
    data class SortPicked(val key: LibrarySortKey) : LibraryEvent

    /** Draws every list of the app in this [layout]. */
    data class LayoutPicked(val layout: ListLayout) : LibraryEvent

    /** Opens another screen, and changes nothing here. */
    sealed interface Opening : LibraryEvent

    data class TitleClicked(val mediaId: Int) : Opening

    data class EditClicked(val mediaId: Int) : Opening

    /** One more episode or chapter. */
    data class PlusOneClicked(val mediaId: Int) : LibraryEvent

    /** Sync now, with an indicator over what is shown. */
    data object Refresh : LibraryEvent

    /** Sync now, after the Library couldn't be loaded. */
    data object Retry : LibraryEvent

    data object LogInClicked : Opening

    data object BrowseDiscoverClicked : Opening

    /**
     * The Library came on screen. [picks] is how many times it has been picked in the navigation bar or rail: the same
     * number as before is a return from a screen above it.
     */
    data class Shown(val picks: Int) : LibraryEvent

    /** The Library came on screen, or has been there for another minute. */
    data object MinutePassed : LibraryEvent
}

internal sealed interface LibrarySideEffect {

    data class OpenMedia(val mediaId: Int) : LibrarySideEffect

    data class OpenEditEntry(val mediaId: Int) : LibrarySideEffect

    /** A +1 completed the entry of [title]. One that isn't [scored] can be now. */
    data class Completed(val mediaId: Int, val title: String, val scored: Boolean) : LibrarySideEffect

    data object OpenLogin : LibrarySideEffect

    data object OpenDiscover : LibrarySideEffect
}
