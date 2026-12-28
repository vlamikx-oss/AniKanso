// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.designsystem.component.GenreAndTagOptions
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SearchRequest
import dev.vlamikx.anikanso.feature.discover.domain.SearchSort
import dev.vlamikx.anikanso.feature.discover.domain.mediaType

/**
 * What the search shows, apart from its results: those are Paging's, so the ViewModel gives them in a stream of their own
 * (ADR-0054).
 *
 * The results are those of [request]. [query] follows the field when the typing stops, and is empty while the field
 * has too little to search for. The [filters] and the [sort] are for anime and manga: people have none, and the ones that
 * are set stay for the way back. [look] is null until it has been read from the device, which is quick. [refreshing] is
 * while someone waits for newer results. [newestYear] is the last one to filter by, and [genresAndTags] what the picker
 * offers. [library] is null for a Guest.
 *
 * Without [canFilterByLibrary] the filter for the Library is hidden and does nothing. It stays set for when the Viewer
 * has logged in again.
 */
@Immutable
internal data class SearchState(
    val type: SearchType,
    val newestYear: Int,
    val query: String = "",
    val filters: SearchFilters = SearchFilters(),
    val sort: SearchSort = SearchSort.RELEVANCE,
    val look: SearchLook? = null,
    val refreshing: Boolean = false,
    val genresAndTags: GenresAndTagsState = GenresAndTagsState.Loading,
    val library: ViewerLibrary? = null,
    val canFilterByLibrary: Boolean = false,
) {
    /** The [filters] that a search can use now. */
    private val usedFilters: SearchFilters get() = if (canFilterByLibrary) filters else filters.copy(library = null)

    /** What is searched for, or null while there is nothing to search for. */
    val request: SearchRequest? get() = SearchRequest.of(type, query, usedFilters, sort)

    /** Whether a filter keeps something out of the results. */
    val isFiltered: Boolean get() = type.mediaType != null && !usedFilters.isEmpty
}

/** How the titles are drawn, and the languages that titles and people are named in. */
@Immutable
internal data class SearchLook(
    val layout: ListLayout,
    val titleLanguage: TitleLanguage,
    val nameLanguage: StaffNameLanguage,
)

/** What there is to pick from in the picker of genres and tags. */
@Immutable
internal sealed interface GenresAndTagsState {
    /** Nothing is stored yet, and it's being fetched, or nobody has opened the picker. */
    data object Loading : GenresAndTagsState

    /** Nothing is stored, and it couldn't be fetched. */
    data class Failed(val failure: LoadFailure) : GenresAndTagsState

    data class Loaded(val options: GenreAndTagOptions) : GenresAndTagsState
}

/** What the search reports to its ViewModel. */
internal sealed interface SearchEvent {

    /** Open what the search found. */
    sealed interface ResultClicked : SearchEvent

    /** Open the anime or manga [mediaId]. */
    data class MediaClicked(val mediaId: Int) : ResultClicked

    /** Open the page of the character, the staff member or the studio [id]. */
    data class PersonClicked(val kind: PersonKind, val id: Int) : ResultClicked

    /** The field has [text] now. */
    data class TextChanged(val text: String) : SearchEvent

    /** Search for [text] at once, without waiting for more of it. */
    data class Submitted(val text: String) : SearchEvent

    data class TypePicked(val type: SearchType) : SearchEvent

    data class FiltersPicked(val filters: SearchFilters) : SearchEvent

    /** The picker of genres and tags shows, or someone tries again there: it needs something to pick from. */
    data object GenresAndTagsNeeded : SearchEvent

    data class SortPicked(val sort: SearchSort) : SearchEvent

    /** Fetch the results again from their start, however new they are. */
    data object Refresh : SearchEvent

    data object BackClicked : SearchEvent
}

internal sealed interface SearchSideEffect {

    data class OpenMedia(val mediaId: Int) : SearchSideEffect

    data class OpenPerson(val kind: PersonKind, val id: Int) : SearchSideEffect

    /** The list has to load again: only the one who shows Paging's items can tell it to. */
    data object ReloadResults : SearchSideEffect

    /** The refresh someone asked for failed, and the list still shows what it did. */
    data class RefreshFailed(val failure: LoadFailure) : SearchSideEffect

    data object GoBack : SearchSideEffect
}
