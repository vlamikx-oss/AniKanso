// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.library.domain.LibraryFilters
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The open search before anything is typed: the tabs are still there. */
@FormFactorPreviews
@Composable
internal fun LibrarySearchOpenPreview() = SearchPreview(LibrarySearch(), content = PreviewWatching)

/** The entries it finds have any status, which each says with its icon. */
@FormFactorPreviews
@Composable
internal fun LibrarySearchPreview() = SearchPreview(
    LibrarySearch("er"),
    PreviewItems.mapIndexed { index, item ->
        item.copy(status = MediaListStatus.entries[index % MediaListStatus.entries.size], showStatus = true)
    },
)

/** The filters alone find something too. */
@FormFactorPreviews
@Composable
internal fun LibrarySearchFilteredPreview() = SearchPreview(
    LibrarySearch(
        filters = LibraryFilters(
            statuses = setOf(MediaListStatus.CURRENT, MediaListStatus.PAUSED),
            formats = setOf(MediaFormat.TV),
            genres = setOf("Drama"),
            excludedGenres = setOf("Horror"),
            fromYear = 2010,
        ),
    ),
    PreviewItems.mapIndexed { index, item ->
        item.copy(
            status = if (index % 3 == 1) MediaListStatus.PAUSED else MediaListStatus.CURRENT,
            showStatus = true,
        )
    },
)

@FormFactorPreviews
@Composable
internal fun LibrarySearchNoMatchPreview() = SearchPreview(LibrarySearch("attack titan"), emptyList())

@FormFactorPreviews
@Composable
internal fun LibrarySearchNoFilterMatchPreview() = SearchPreview(
    LibrarySearch(filters = LibraryFilters(formats = setOf(MediaFormat.ONE_SHOT))),
    emptyList(),
    type = MediaType.MANGA,
)

@Composable
private fun SearchPreview(search: LibrarySearch, found: List<LibraryItem>, type: MediaType = MediaType.ANIME) =
    SearchPreview(search, LibraryContent.Found(search, found.toImmutableList()), type)

@Composable
private fun SearchPreview(search: LibrarySearch, content: LibraryContent, type: MediaType = MediaType.ANIME) {
    val bar =
        LibrarySearchState(
            PreviewPage.now,
            newestYear = 2027,
            search.filters,
            persistentListOf("Action", "Drama", "Horror"),
        )
    AniKansoPreview {
        LibraryScreen(
            state = PreviewPage.copy(type = type, search = bar, content = content),
            onEvent = {},
            searchText = rememberTextFieldState(search.query),
        )
    }
}
