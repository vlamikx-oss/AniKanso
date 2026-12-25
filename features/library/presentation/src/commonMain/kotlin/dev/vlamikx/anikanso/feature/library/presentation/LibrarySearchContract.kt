// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.feature.library.domain.LibraryFilters
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlin.time.Instant

/**
 * The search that is open in the place of the top bar: what its chips are set to, the [genres] they offer and the
 * [newestYear]. The field keeps its text itself, for as long as the search that opened at [openedAt] does.
 */
@Immutable
internal data class LibrarySearchState(
    val openedAt: Instant,
    val newestYear: Int,
    val filters: LibraryFilters = LibraryFilters(),
    val genres: ImmutableList<String> = persistentListOf(),
)

/** What the user can do in the Library's search. */
internal sealed interface LibrarySearchEvent : LibraryEvent {

    data object Opened : LibrarySearchEvent

    /** The field has [text] now. */
    data class TextChanged(val text: String) : LibrarySearchEvent

    data class FiltersPicked(val filters: LibraryFilters) : LibrarySearchEvent

    /** Forget what was typed and picked, and stay in the search. */
    data object Cleared : LibrarySearchEvent

    /** Go back to the tabs. Nothing of the search is kept. */
    data object Closed : LibrarySearchEvent
}
